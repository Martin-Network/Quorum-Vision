#!/usr/bin/env python3

import argparse
import os
import sys
import time
from pathlib import Path

from minio import Minio
from minio.error import S3Error

MAX_RETRIES = 30
RETRY_INTERVAL = 10

def wait_for_minio(client, max_retries=MAX_RETRIES):
    print(f"Waiting for MinIO ...")
    for attempt in range(max_retries):
        try:
            buckets = client.list_buckets()
            print(f"MinIO ready - {len(list(buckets))} buckets")
            return True
        except Exception as e:
            print(f"MinIO attempt {attempt + 1}/{max_retries}: {type(e).__name__}")
            time.sleep(RETRY_INTERVAL)
    print("MinIO timeout!")
    return False

def main():
    parser = argparse.ArgumentParser(description="Upload weights + metadata")
    parser.add_argument("weights_dir", help="Weights directory")
    parser.add_argument("--bucket", default="models")
    args = parser.parse_args()

    print(f"Starting upload: {args.weights_dir} → {args.bucket}")

    # DEBUG: Env vars
    host = os.getenv('MINIO_HOST', 'NOT SET')
    user = os.getenv('MINIO_ACCESS_KEY', 'NOT SET')
    print(f"MinIO: {host} (user: {user[:4]}****)")

    client = Minio(
        os.getenv('MINIO_HOST', ''),
        access_key=os.getenv('MINIO_ACCESS_KEY', ''),
        secret_key=os.getenv('MINIO_SECRET_KEY', ''),
        secure=False
    )

    if not wait_for_minio(client):
        sys.exit(1)

    # Bucket
    try:
        if not client.bucket_exists(args.bucket):
            client.make_bucket(args.bucket)
            print(f"Created '{args.bucket}'")
        else:
            print(f"Using existing '{args.bucket}'")
    except S3Error as e:
        print(f"Bucket error: {e}")
        sys.exit(1)

    # Find .pt AND .json files
    pt_files = list(Path(args.weights_dir).rglob("*.pt"))
    json_files = list(Path(args.weights_dir).rglob("*.json"))
    
    all_files = pt_files + json_files
    print(f"Found {len(pt_files)} .pt + {len(json_files)} .json files:")
    for f in all_files:
        print(f"  - {f}")

    if not pt_files:
        print("No .pt files found! Check /weights directory.")
        sys.exit(1)

    uploaded = 0
    for file_path in all_files:
        local_path = str(file_path)
        object_name = os.path.basename(local_path)
        file_type = "model" if file_path.suffix == ".pt" else "metadata"

        print(f"Uploading {file_type}: {local_path}...")
        for attempt in range(MAX_RETRIES):
            try:
                client.fput_object(args.bucket, object_name, local_path)
                print(f"✓ Success: {object_name}")
                uploaded += 1
                break
            except S3Error as e:
                if attempt == MAX_RETRIES - 1:
                    print(f"Uploading {file_type}(s) to MinIO failed: {e}")
                    print(f"Exhausted all {MAX_RETRIES} retries. Exiting ...")
                    sys.exit(1)
                print(f"Retry {file_type} upload attempt {attempt + 1}/{MAX_RETRIES}: {e}")
                print(f"Waiting {RETRY_INTERVAL} seconds before retrying ...")
                time.sleep(RETRY_INTERVAL)

    print(f"✅ Uploaded {uploaded}/{len(all_files)} files ({len(pt_files)} models + {len(json_files)} metadata).")
    sys.exit(0)

if __name__ == "__main__":
    main()
