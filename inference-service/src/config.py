import logging
import os
from dataclasses import dataclass, field
from typing import Any, Dict, List


def _default_normalize_mean() -> List[float]:
    return [0.5071, 0.4867, 0.4408]


def _default_normalize_std() -> List[float]:
    return [0.2675, 0.2565, 0.2761]

@dataclass
class Config:
    """ CatCNN Inference Service """
    rabbitmq_host: str = os.getenv('RABBITMQ_HOST', '')
    rabbitmq_port: int = int(os.getenv('RABBITMQ_PORT', ''))
    rabbitmq_user: str = os.getenv('RABBITMQ_USER', '')
    rabbitmq_pass: str = os.getenv('RABBITMQ_PASSWORD', '')
    queue_request: str = os.getenv('RABBITMQ_QUEUE_NAME_CONSUME', '')
    queue_result: str = os.getenv('RABBITMQ_QUEUE_NAME_PUBLISH', '')

    minio_host: str = os.getenv('MINIO_HOST', '')
    minio_access_key: str = os.getenv('MINIO_USER', '')
    minio_secret_key: str = os.getenv('MINIO_PASSWORD', '')
    minio_bucket: str = os.getenv('MINIO_BUCKET', '')

    model_name: str = os.getenv('MODEL_NAME', '')
    model_classes: List[str] = field(default_factory=list)
    num_classes: int = field(default=7, metadata={'env': 'NUM_CLASSES'})

    # CatCNN Dataset Norm Values
    model_normalize_mean: List[float] = field(default_factory=_default_normalize_mean)
    model_normalize_std: List[float] = field(default_factory=_default_normalize_std)
    input_size: int = field(default=224, metadata={'env': 'INPUT_SIZE'})

    # Service Tuning
    log_level: str = os.getenv('LOG_LEVEL', 'INFO')
    prefetch_count: int = int(os.getenv('PREFETCH_COUNT', '1'))
    max_workers: int = int(os.getenv('MAX_WORKERS', '4'))

    # Internal paths (ephemeral - NO mounts needed)
    _tmp_models_dir: str = '/tmp/models'
    _tmp_logs_dir: str = '/tmp/logs'

    def __post_init__(self):
        # Internal ephemeral dirs for models and logs
        os.makedirs(self._tmp_models_dir, exist_ok=True)
        os.makedirs(self._tmp_logs_dir, exist_ok=True)

        # Logging
        logging.getLogger().setLevel(self.log_level)

        log = logging.getLogger(__name__)
        log.info(f"Config loaded: {self.model_name}")

    """ Ephemeral local model path """

    @property
    def model_path_local(self) -> str:
        return os.path.join(self._tmp_models_dir, self.model_name)

    """ Ephemeral logs dir """

    @property
    def logs_dir(self) -> str:
        return self._tmp_logs_dir

    def load_model_metadata(self, labels_data: Dict[str, Any]):
        """Load classes/num_classes from MinIO JSON."""
        self.model_classes = labels_data["labels"]
        self.num_classes = labels_data["num_classes"]
        logging.getLogger(__name__).info(f"Loaded {len(self.model_classes)} classes from metadata")