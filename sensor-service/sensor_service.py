import asyncio
import base64
import json
import logging
import os
import random
import time
import uuid
from datetime import datetime, timezone
from enum import Enum
from pathlib import Path
from typing import Optional, Tuple

import paho.mqtt.client as mqtt
from PIL import Image, UnidentifiedImageError

log = logging.getLogger("sensor")
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)

class BandwidthCondition(str, Enum):
    HIGH = "HIGH"
    MEDIUM = "MEDIUM"
    LOW = "LOW"

class CompressionCodec(str, Enum):
    WEBP = "webp"
    JPEG2000 = "jpeg2000"

class SensorService:
    def __init__(
        self,
        mqtt_broker: str = "localhost",
        mqtt_port: int = 1883,
        mqtt_topic: str = "sensor.captured",
        image_dataset_path: str = "./dataset",
        bandwidth_cycle_seconds: int = 5,
        codec: str = "webp",
    ):
        self.mqtt_broker = mqtt_broker
        self.mqtt_port = mqtt_port
        self.mqtt_topic = mqtt_topic
        self.image_dataset_path = Path(image_dataset_path)
        self.bandwidth_cycle_seconds = bandwidth_cycle_seconds
        self.codec = CompressionCodec(codec.lower())

        # MQTT client
        self.mqtt_client = mqtt.Client(client_id=f"sensor-{uuid.uuid4()}")
        self.mqtt_client.on_connect = self._on_mqtt_connect
        self.mqtt_client.on_publish = self._on_mqtt_publish

        # Current state
        self.current_bandwidth = BandwidthCondition.HIGH
        self.bandwidth_cycle = [BandwidthCondition.HIGH, BandwidthCondition.MEDIUM, BandwidthCondition.LOW]
        self.bandwidth_index = 0
        self.image_files = []
        self.current_image_index = 0
        self.running = False

    def _on_mqtt_connect(self, client, userdata, flags, rc):
        if rc == 0:
            log.info(f"Connected to MQTT broker at {self.mqtt_broker}:{self.mqtt_port}")
        else:
            error_messages = {
                1: "Connection refused - incorrect protocol version",
                2: "Connection refused - invalid client identifier",
                3: "Connection refused - server unavailable",
                4: "Connection refused - bad username or password",
                5: "Connection refused - not authorised"
            }
            error_msg = error_messages.get(rc, f"Unknown error code: {rc}")
            log.error(f"Failed to connect to MQTT broker at {self.mqtt_broker}:{self.mqtt_port}, return code {rc}: {error_msg}")

    def _on_mqtt_publish(self, client, userdata, mid):
        log.debug(f"Message {mid} published successfully")

    def connect_mqtt(self):
        try:
            log.info(f"Attempting to connect to MQTT broker at {self.mqtt_broker}:{self.mqtt_port}")
            self.mqtt_client.connect(self.mqtt_broker, self.mqtt_port, 60)
            self.mqtt_client.loop_start()
            # Wait a bit to ensure connection is established
            time.sleep(1)
            if not self.mqtt_client.is_connected():
                raise ConnectionError(
                    f"Failed to establish MQTT connection to {self.mqtt_broker}:{self.mqtt_port}. "
                    f"Connection timeout after 1 second."
                )
            log.info("MQTT client started and connected successfully")
        except ConnectionError:
            log.error(f"Connection error to MQTT broker at {self.mqtt_broker}:{self.mqtt_port}", exc_info=True)
            raise
        except Exception as e:
            log.error(f"Unexpected error connecting to MQTT broker at {self.mqtt_broker}:{self.mqtt_port}: {e}", exc_info=True)
            raise ConnectionError(f"Failed to connect to MQTT broker: {e}") from e

    def disconnect_mqtt(self):
        try:
            if self.mqtt_client.is_connected():
                self.mqtt_client.loop_stop()
                self.mqtt_client.disconnect()
                log.info("MQTT client disconnected successfully")
            else:
                log.warning("Attempted to disconnect MQTT client that was not connected")
        except Exception as e:
            log.error(f"Error disconnecting MQTT client: {e}", exc_info=True)

    def load_image_dataset(self):
        try:
            if not self.image_dataset_path.exists():
                log.warning(f"Dataset path {self.image_dataset_path} does not exist. Service will not be able to capture images.")
                self.image_files = []
                return

            if not self.image_dataset_path.is_dir():
                log.error(f"Dataset path {self.image_dataset_path} exists but is not a directory.")
                self.image_files = []
                return

            # Supported image formats
            extensions = {".jpg", ".jpeg", ".png", ".webp", ".bmp", ".tiff"}
            try:
                self.image_files = [
                    f for f in self.image_dataset_path.iterdir()
                    if f.is_file() and f.suffix.lower() in extensions
                ]
            except PermissionError as e:
                log.error(f"Permission denied accessing dataset path {self.image_dataset_path}: {e}")
                self.image_files = []
                return
            except Exception as e:
                log.error(f"Unexpected error reading dataset path {self.image_dataset_path}: {e}", exc_info=True)
                self.image_files = []
                return

            if not self.image_files:
                log.warning(f"No images found in {self.image_dataset_path}. Supported formats: {', '.join(extensions)}")
            else:
                log.info(f"Loaded {len(self.image_files)} images from dataset at {self.image_dataset_path}")
        except Exception as e:
            log.error(f"Unexpected error loading image dataset from {self.image_dataset_path}: {e}", exc_info=True)
            self.image_files = []

    def get_compression_quality(self, bandwidth: BandwidthCondition) -> int:
        quality_map = {
            BandwidthCondition.HIGH: 100,  # Lossless
            BandwidthCondition.MEDIUM: 50,  # Lossy
            BandwidthCondition.LOW: 25,  # Lossy
        }
        return quality_map[bandwidth]

    def compress_image(self, image_path: Path, quality: int) -> Tuple[bytes, str]:
        output = None
        try:
            if not image_path.exists():
                raise FileNotFoundError(f"Image file not found: {image_path}")
            
            if not image_path.is_file():
                raise ValueError(f"Path is not a file: {image_path}")
            
            log.debug(f"Opening image for compression: {image_path}")
            img = Image.open(image_path)
            
            # Validate image was opened successfully
            if img is None:
                raise ValueError(f"Failed to open image: {image_path}")
            
            # Convert to RGB if necessary (for WebP)
            if img.mode in ("RGBA", "LA", "P"):
                background = Image.new("RGB", img.size, (255, 255, 255))
                # Handle palette mode: convert to RGBA first
                if img.mode == "P":
                    img = img.convert("RGBA")
                # Use alpha channel as mask for RGBA and LA modes
                if img.mode in ("RGBA", "LA"):
                    mask = img.split()[-1]  # Last channel is alpha
                    background.paste(img, mask=mask)
                else:
                    background.paste(img)
                img = background
            elif img.mode != "RGB":
                img = img.convert("RGB")

            # Compress based on codec
            output = image_path.parent / f"temp_{uuid.uuid4()}.{self.codec.value}"
            
            try:
                if self.codec == CompressionCodec.WEBP:
                    img.save(output, "WEBP", quality=quality, method=6)
                    codec_name = "WebP"
                elif self.codec == CompressionCodec.JPEG2000:
                    # JPEG2000 compression - try multiple methods for compatibility
                    try:
                        # Method 1: Try with quality parameter directly (simpler, more compatible)
                        img.save(output, "JPEG2000", quality=quality)
                        codec_name = "JPEG2000"
                    except (TypeError, ValueError) as e1:
                        try:
                            # Method 2: Try with quality_layers (rate-based, 0.0-1.0)
                            # Convert quality (0-100) to rate (0.0-1.0)
                            rate = quality / 100.0
                            img.save(output, "JPEG2000", quality_layers=[rate])
                            codec_name = "JPEG2000"
                        except (TypeError, ValueError) as e2:
                            try:
                                # Method 3: Try original method with quality_mode
                                img.save(output, "JPEG2000", quality_mode="rates", quality_layers=[quality])
                                codec_name = "JPEG2000"
                            except Exception as e3:
                                log.error(
                                    f"All JPEG2000 compression methods failed. "
                                    f"Method 1: {e1}, Method 2: {e2}, Method 3: {e3}"
                                )
                                raise e3
                else:
                    # Fallback to WebP
                    log.warning(f"Unknown codec {self.codec}, falling back to WebP")
                    img.save(output, "WEBP", quality=quality)
                    codec_name = "WebP"
            except Exception as e:
                log.error(f"Error saving compressed image with codec {self.codec}: {e}", exc_info=True)
                raise

            # Read compressed image
            try:
                with open(output, "rb") as f:
                    compressed_data = f.read()
                
                if not compressed_data:
                    raise ValueError(f"Compressed image file is empty: {output}")
                
                log.debug(f"Successfully compressed image {image_path} to {len(compressed_data)} bytes using {codec_name}")
            except Exception as e:
                log.error(f"Error reading compressed image file {output}: {e}", exc_info=True)
                raise

            # Cleanup temp file
            try:
                output.unlink()
            except Exception as e:
                log.warning(f"Failed to delete temporary file {output}: {e}")

            return compressed_data, codec_name

        except UnidentifiedImageError as e:
            log.error(f"Image file format not recognized or corrupted: {image_path}: {e}")
            raise ValueError(f"Invalid image format: {image_path}") from e
        except FileNotFoundError as e:
            log.error(f"Image file not found: {image_path}: {e}")
            raise
        except PermissionError as e:
            log.error(f"Permission denied accessing image file: {image_path}: {e}")
            raise
        except Exception as e:
            log.error(f"Unexpected error compressing image {image_path}: {e}", exc_info=True)
            # Cleanup temp file if it exists
            if output and output.exists():
                try:
                    output.unlink()
                except Exception:
                    pass
            raise

    def cycle_bandwidth(self):
        self.bandwidth_index = (self.bandwidth_index + 1) % len(self.bandwidth_cycle)
        self.current_bandwidth = self.bandwidth_cycle[self.bandwidth_index]
        log.info(f"Bandwidth condition changed to: {self.current_bandwidth}")

    def capture_and_publish(self) -> bool:
        if not self.image_files:
            log.warning("No images available in dataset. Cannot capture and publish.")
            return False

        if not self.mqtt_client.is_connected():
            log.error("MQTT client is not connected. Cannot publish image.")
            return False

        image_id = None
        try:
            # Get next image (cycle through dataset)
            if self.current_image_index >= len(self.image_files):
                log.warning(f"Image index {self.current_image_index} out of bounds, resetting to 0")
                self.current_image_index = 0
            
            image_path = self.image_files[self.current_image_index]
            self.current_image_index = (self.current_image_index + 1) % len(self.image_files)

            # Validate image path
            if not image_path.exists():
                log.error(f"Image file no longer exists: {image_path}")
                return False

            # Generate UUID and timestamp
            image_id = str(uuid.uuid4())
            captured_at = datetime.now(timezone.utc)

            # Get compression quality based on current bandwidth
            quality = self.get_compression_quality(self.current_bandwidth)

            # Compress image
            try:
                compressed_image, codec_name = self.compress_image(image_path, quality)
            except Exception as e:
                log.error(f"Failed to compress image {image_path} for imageId {image_id}: {e}", exc_info=True)
                return False

            if not compressed_image:
                log.error(f"Compressed image is empty for imageId {image_id}")
                return False

            # Encode image to base64
            try:
                image_base64 = base64.b64encode(compressed_image).decode("utf-8")
            except Exception as e:
                log.error(f"Failed to encode image to base64 for imageId {image_id}: {e}", exc_info=True)
                return False

            # Create payload according to AsyncAPI schema
            try:
                payload = {
                    "id": image_id,
                    "capturedAt": captured_at.isoformat(),
                    "bandwidth": self.current_bandwidth.value,
                    "compressionProfile": {
                        "codec": codec_name,
                        "quality": quality,
                    },
                    "image": image_base64,
                }
                message = json.dumps(payload)
            except Exception as e:
                log.error(f"Failed to create JSON payload for imageId {image_id}: {e}", exc_info=True)
                return False

            # Publish to MQTT
            try:
                result = self.mqtt_client.publish(self.mqtt_topic, message, qos=1)
                
                if result.rc == mqtt.MQTT_ERR_SUCCESS:
                    log.info(
                        f"Published image {image_id} (bandwidth={self.current_bandwidth.value}, "
                        f"codec={codec_name}, quality={quality}, size={len(compressed_image)} bytes)"
                    )
                    return True
                else:
                    error_messages = {
                        mqtt.MQTT_ERR_NO_CONN: "No connection",
                        mqtt.MQTT_ERR_CONN_LOST: "Connection lost",
                        mqtt.MQTT_ERR_PAYLOAD_SIZE: "Payload too large",
                        mqtt.MQTT_ERR_QUEUE_SIZE: "Message queue full"
                    }
                    error_msg = error_messages.get(result.rc, f"Unknown error code: {result.rc}")
                    log.error(f"Failed to publish message for imageId {image_id}, return code {result.rc}: {error_msg}")
                    return False
            except Exception as e:
                log.error(f"Exception during MQTT publish for imageId {image_id}: {e}", exc_info=True)
                return False

        except IndexError as e:
            log.error(f"Index error accessing image files: {e}", exc_info=True)
            return False
        except Exception as e:
            log.error(f"Unexpected error capturing and publishing image (imageId: {image_id}): {e}", exc_info=True)
            return False

    async def run_continuous(self):
        self.running = True
        last_bandwidth_change = time.time()
        consecutive_failures = 0
        max_consecutive_failures = 10

        log.info("Starting continuous sensor operation...")
        
        if not self.image_files:
            log.error("Cannot start continuous operation: No images loaded in dataset")
            self.running = False
            return

        if not self.mqtt_client.is_connected():
            log.error("Cannot start continuous operation: MQTT client is not connected")
            self.running = False
            return

        while self.running:
            try:
                # Check if bandwidth cycle time has elapsed
                current_time = time.time()
                if current_time - last_bandwidth_change >= self.bandwidth_cycle_seconds:
                    self.cycle_bandwidth()
                    last_bandwidth_change = current_time

                # Capture and publish image
                success = self.capture_and_publish()
                if not success:
                    consecutive_failures += 1
                    log.warning(
                        f"Failed to capture and publish image (consecutive failures: {consecutive_failures}/{max_consecutive_failures}), continuing..."
                    )
                    
                    # Stop if too many consecutive failures
                    if consecutive_failures >= max_consecutive_failures:
                        log.error(
                            f"Too many consecutive failures ({consecutive_failures}). "
                            f"Stopping continuous operation to prevent resource waste."
                        )
                        self.running = False
                        break
                else:
                    consecutive_failures = 0  # Reset on success

                # Wait random interval between 1 and 5 seconds
                wait_time = random.uniform(1, 5)
                log.debug(f"Waiting for {wait_time:.2f} seconds before next capture...")
                await asyncio.sleep(wait_time)

            except asyncio.CancelledError:
                log.info("Continuous operation cancelled")
                break
            except Exception as e:
                consecutive_failures += 1
                log.error(f"Error in continuous operation (consecutive failures: {consecutive_failures}): {e}", exc_info=True)
                
                if consecutive_failures >= max_consecutive_failures:
                    log.error(
                        f"Too many consecutive errors ({consecutive_failures}). "
                        f"Stopping continuous operation."
                    )
                    self.running = False
                    break
                
                await asyncio.sleep(1)

    def stop(self):
        self.running = False
        log.info("Stopping sensor service...")

# Global sensor service instance
_sensor_service: Optional[SensorService] = None

def get_sensor_service() -> SensorService:
    global _sensor_service
    if _sensor_service is None:
        _sensor_service = SensorService(
            mqtt_broker=os.getenv("MQTT_BROKER_HOST", "mosquitto"),
            mqtt_port=int(os.getenv("MQTT_BROKER_PORT", "1883")),
            mqtt_topic=os.getenv("MQTT_TOPIC_SENSOR_CAPTURED", "sensor.captured"),
            image_dataset_path=os.getenv("IMAGE_DATASET_PATH", "./dataset"),
            bandwidth_cycle_seconds=int(os.getenv("BANDWIDTH_CYCLE_SECONDS", "5")),
            codec=os.getenv("COMPRESSION_CODEC", "webp"),
        )
        _sensor_service.load_image_dataset()
        _sensor_service.connect_mqtt()
    return _sensor_service
