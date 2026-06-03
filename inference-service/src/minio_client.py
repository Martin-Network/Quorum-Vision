#!/usr/bin/env python3

import logging
import os
import time
import json
from typing import Optional, Dict, Any

from minio import Minio
from minio.error import S3Error

from config import Config

log = logging.getLogger(__name__)

class MinioModelStore:
    def __init__(self, config: Optional[Config] = None):
        self.config = config or Config()
        log.info(f"Connecting to MinIO: {self.config.minio_host}")

        self.client = Minio(
            self.config.minio_host,
            access_key=self.config.minio_access_key,
            secret_key=self.config.minio_secret_key,
            secure=False
        )
        self.bucket = self.config.minio_bucket
        os.makedirs('/tmp/models', exist_ok=True)
        self.model_path_local = f'/tmp/models/{self.config.model_name}'
        self.labels_path_local = f'/tmp/models/{os.path.splitext(self.config.model_name)[0]}.json'

    def wait_for_minio(self, max_retries=30):
        """Wait + retry connection."""
        for attempt in range(max_retries):
            try:
                self.client.list_buckets()
                log.info(f"MinIO ready: {self.config.minio_host}")
                return True
            except Exception as e:
                log.warning(f"MinIO attempt {attempt + 1}: {e}")
                time.sleep(5)
        raise ConnectionError("MinIO is unreachable")

    def ensure_bucket(self):
        self.wait_for_minio()

        try:
            if not self.client.bucket_exists(self.bucket):
                self.client.make_bucket(self.bucket)
                log.info(f"Created '{self.bucket}'")
            else:
                log.info(f"Using '{self.bucket}'")
        except S3Error as e:
            log.error(f"Bucket '{self.bucket}' error: {e}")
            raise

    def download_model(self) -> tuple[str, Dict[str, Any]]:
        """Download model.pt + labels.json, return paths + labels dict."""
        self.ensure_bucket()

        # Clean existing files
        for path in [self.model_path_local, self.labels_path_local]:
            if os.path.exists(path):
                os.unlink(path)

        # Download model
        self.client.fget_object(self.bucket, self.config.model_name, self.model_path_local)
        os.chmod(self.model_path_local, 0o644)
        log.info(f"Downloaded {self.config.model_name} → {self.model_path_local}")

        # Download labels (same basename + .json)
        labels_remote = f"{os.path.splitext(self.config.model_name)[0]}.json"
        self.client.fget_object(self.bucket, labels_remote, self.labels_path_local)
        os.chmod(self.labels_path_local, 0o644)
        log.info(f"Downloaded {labels_remote} → {self.labels_path_local}")

        # Load labels into dict
        with open(self.labels_path_local, 'r') as f:
            labels_data = json.load(f)
        
        log.info(f"Loaded labels: {len(labels_data.get('labels', []))} classes")
        return self.model_path_local, labels_data

    def model_exists_remote(self) -> bool:
        try:
            self.client.stat_object(self.bucket, self.config.model_name)
            return True
        except S3Error:
            return False

    def labels_exist_remote(self) -> bool:
        """Check if labels JSON exists remotely."""
        try:
            labels_remote = f"{os.path.splitext(self.config.model_name)[0]}.json"
            self.client.stat_object(self.bucket, labels_remote)
            return True
        except S3Error:
            return False
