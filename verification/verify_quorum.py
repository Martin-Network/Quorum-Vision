import os
import json
import uuid
import time
import base64
import requests
import redis
import pika
import subprocess
import paho.mqtt.client as mqtt
from minio import Minio
from io import BytesIO
from datetime import datetime, timezone

# --- Configuration (matching .env and compose.yml) ---
RABBITMQ_HOST = "localhost"
RABBITMQ_PORT = 5672
RABBITMQ_USER = "changeme"
RABBITMQ_PASS = "changeme"
# QUEUE_NAME = "registry.quorum.store.image" # No longer publishing directly to RabbitMQ

MQTT_BROKER = "localhost"
MQTT_PORT = 1883
MQTT_TOPIC = "sensor.captured"

MINIO_ENDPOINT = "localhost:9000"
MINIO_ACCESS_KEY = "changeme"
MINIO_SECRET_KEY = "changeme_minio"

REDIS_HOST = "localhost"
REDIS_PORT = 6379
REDIS_PASS = "changeme"

QUORUM_API_URL = "http://localhost:8080" # direct access to instance 1

# --- Helpers ---

def get_minio_client():
    return Minio(
        MINIO_ENDPOINT,
        access_key=MINIO_ACCESS_KEY,
        secret_key=MINIO_SECRET_KEY,
        secure=False
    )

def get_redis_client():
    return redis.Redis(host=REDIS_HOST, port=REDIS_PORT, password=REDIS_PASS, decode_responses=True)

def generate_dummy_image():
    # Create a small valid 1x1 PNG image (Red Pixel)
    # This avoids potential issues with minimal WebP and OpenCV
    png_b64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    return png_b64 # Return string for JSON

def print_pass(msg):
    print(f"\033[92m[PASS] {msg}\033[0m")

def print_fail(msg):
    print(f"\033[91m[FAIL] {msg}\033[0m")

def print_info(msg):
    print(f"\033[94m[INFO] {msg}\033[0m")

def check_logs_for_id(image_id, grep_pattern):
    # Check logs of both instances
    for container in ["quorum-manager-instance1", "quorum-manager-instance2"]:
        try:
            cmd = f"docker logs {container} 2>&1 | grep '{image_id}' | grep '{grep_pattern}'"
            result = subprocess.run(cmd, shell=True, capture_output=True, text=True)
            if result.returncode == 0 and result.stdout.strip():
                return container, result.stdout.strip()
        except Exception as e:
            print_fail(f"Error checking logs for {container}: {e}")
    return None, None

# --- Tests ---

def verify_end_to_end_workflow():
    print_info("--- Starting End-to-End (MQTT) Workflow Verification ---")
    
    image_id = str(uuid.uuid4())
    image_b64 = generate_dummy_image()
    
    # 1. Publish to MQTT (Simulate Sensor)
    try:
        payload = {
            "id": image_id,
            "capturedAt": datetime.now(timezone.utc).isoformat(),
            "bandwidth": "HIGH",
            "compressionProfile": {
                "codec": "png",
                "quality": 100
            },
            "image": image_b64
        }
        
        client = mqtt.Client() # Protocol v3.1.1 usually default
        client.connect(MQTT_BROKER, MQTT_PORT, 60)
        client.publish(MQTT_TOPIC, json.dumps(payload))
        client.disconnect()
        print_pass(f"Published image {image_id} to MQTT topic {MQTT_TOPIC}")
        
    except Exception as e:
        print_fail(f"Failed to publish to MQTT: {e}")
        return None, None

    # 2. Wait for Processing (Mosquitto -> Registry -> RabbitMQ -> Quorum)
    print_info("Waiting 10s for asynchronous processing pipeline...")
    time.sleep(10) 

    # 3. Verify Redis Hash
    try:
        r = get_redis_client()
        stored_hash = r.get(image_id)
        if stored_hash:
            print_pass(f"Redis has hash for {image_id}: {stored_hash}")
        else:
            print_fail(f"Redis missing hash for {image_id}")
            return None, None
    except Exception as e:
        print_fail(f"Redis check failed: {e}")
        return None, None

    # 4. Verify MinIO Replicas
    try:
        mc = get_minio_client()
        buckets = mc.list_buckets()
        replica_count = 0
        
        # Check thumbnail
        try:
            mc.stat_object("thumbnails", f"{image_id}.webp")
            print_pass(f"Thumbnail exists in 'thumbnails' bucket")
        except Exception:
            print_fail(f"Thumbnail missing in 'thumbnails' bucket")

        # Check replicas
        replica_buckets = []
        for bucket in buckets:
            if bucket.name.startswith("images-"):
                try:
                    # Note: Original code uses "webp" extension for object names in MinioServiceImpl
                    # private static final String IMAGE_FORMAT = "webp";
                    # even if we sent PNG, the service likely stores it as .webp object name or similar?
                    # Let's check getObjectName in MinioServiceImpl: return imageId + "." + IMAGE_FORMAT;
                    # So it expects .webp.
                    mc.stat_object(bucket.name, f"{image_id}.webp")
                    replica_count += 1
                    replica_buckets.append(bucket.name)
                except Exception:
                    pass
        
        if replica_count >= 3:
             print_pass(f"Found {replica_count} replicas in buckets: {replica_buckets}")
        else:
             print_fail(f"Found only {replica_count} replicas (expected >= 3)")
             
        return image_id, replica_buckets
        
    except Exception as e:
        print_fail(f"MinIO check failed: {e}")
        return None, None

def verify_recovery_with_logs(image_id, replica_buckets):
    if not image_id or not replica_buckets:
        print_fail("Skipping recovery test due to previous failures")
        return

    print_info("\n--- Starting Recovery Workflow Verification (With Log Proof) ---")
    
    mc = get_minio_client()
    target_bucket = replica_buckets[0]
    object_name = f"{image_id}.webp"
    
    # 1. Corrupt one replica
    print_info(f"Corrupting image in bucket {target_bucket}...")
    try:
        mc.put_object(
            target_bucket,
            object_name,
            BytesIO(b"GARBAGE_DATA_CORRUPTION_TEST"),
            len(b"GARBAGE_DATA_CORRUPTION_TEST"),
            content_type="application/octet-stream"
        )
        print_pass(f"Corrupted replica in {target_bucket}")
    except Exception as e:
        print_fail(f"Failed to corrupt replica: {e}")
        return

    # 2. Request Image via API multiple times to ensure we hit the bad replica and trigger recovery
    print_info("Requesting image via API multiple times to trigger consensus/repair...")
    
    repaired = False
    log_found = False
    
    for i in range(30): # Try multiple times
        try:
            resp = requests.get(f"{QUORUM_API_URL}/images/{image_id}")
            if resp.status_code == 200:
                pass # Success is good, but we want to see if repair triggered
            
            # Check logs relative to this image
            # We look for "Hash mismatch" or "Consensus recovery"
            container, log_line = check_logs_for_id(image_id, "Hash mismatch")
            if container:
                print_pass(f"Log Proof found in {container}: '{log_line}'")
                log_found = True
                break
                
            time.sleep(0.5)
            
        except Exception as e:
            print(f"Request {i} failed: {e}")

    if not log_found:
        print_fail("Did NOT find 'Hash mismatch' in logs. Recovery might not have been triggered (lucky hits?) or logging failed.")
    
    # 3. Verify Body and Header restoration
    try:
        stat = mc.stat_object(target_bucket, object_name)
        print_info(f"Replica size after repair attempt: {stat.size} bytes")
        
        if stat.size > 30:
             resp = mc.get_object(target_bucket, object_name)
             content = resp.read()
             if b"PNG" in content or b"RIFF" in content:
                 print_pass(f"Replica in {target_bucket} was physically repaired (Header verified)")
                 repaired = True
             else:
                 print_fail(f"Replica in {target_bucket} has unknown header")
             resp.close()
        else:
             print_fail(f"Replica in {target_bucket} is still small (corrupted)")
             
    except Exception as e:
        print_fail(f"Repair verification failed: {e}")

    if log_found and repaired:
        print_pass(">>> RECOVERY VERIFICATION SUCCESSFUL <<<")
    else:
        print_fail(">>> RECOVERY VERIFICATION FAILED <<<")

def verify_delete_recovery(image_id, replica_buckets):
    if not image_id or not replica_buckets or len(replica_buckets) < 2:
        print_fail("Skipping delete recovery test: not enough replicas or previous failure")
        return

    print_info("\n--- Starting Delete Recovery Workflow Verification ---")
    
    mc = get_minio_client()
    # Use the second bucket (index 1), ensuring we don't use the first one
    target_bucket = replica_buckets[1]
    object_name = f"{image_id}.webp"
    
    # 1. Delete replica
    print_info(f"Deleting image from bucket {target_bucket}...")
    try:
        mc.remove_object(target_bucket, object_name)
        print_pass(f"Deleted replica from {target_bucket}")
    except Exception as e:
        print_fail(f"Failed to delete replica: {e}")
        return

    # 2. Request Image via API
    print_info("Requesting image via API to test availability and trigger repair...")
    repaired = False
    
    for i in range(15): 
        try:
            resp = requests.get(f"{QUORUM_API_URL}/images/{image_id}")
            if resp.status_code == 200:
                pass
            else:
                 print_fail(f"API returned status {resp.status_code}")

            # Check if file is back
            try:
                mc.stat_object(target_bucket, object_name)
                print_pass(f"Replica in {target_bucket} was restored (Read Repair)")
                repaired = True
                break
            except Exception:
                pass
                
            time.sleep(1)
        except Exception as e:
            print(f"Request {i} failed: {e}")

    if repaired:
        print_pass(">>> DELETE RECOVERY VERIFICATION SUCCESSFUL <<<")
    else:
        print_fail(">>> DELETE RECOVERY VERIFICATION FAILED (File not restored) <<<")

if __name__ == "__main__":
    print_info("Waiting 5s for services to stabilize...")
    # time.sleep(5)
    
    img_id, buckets = verify_end_to_end_workflow()
    if img_id:
        verify_recovery_with_logs(img_id, buckets)
        verify_delete_recovery(img_id, buckets)
