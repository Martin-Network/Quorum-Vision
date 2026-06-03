import json
import logging
import signal
import sys
import time
from concurrent.futures import ThreadPoolExecutor

import torch
from pika import PlainCredentials, ConnectionParameters, BlockingConnection
from pika.channel import Channel
from pika.exceptions import AMQPConnectionError
from pika.spec import Basic, BasicProperties

from config import Config
from inference import InferenceEngine
from minio_client import MinioModelStore
from model import load_model

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
    stream=sys.stderr,
    force=True
)
# Suppress overly verbose logs from pika
logging.getLogger('pika').setLevel(logging.WARNING)

log = logging.getLogger(__name__)

service: "InferenceService" = None


class InferenceService:
    def __init__(self, config: Config):
        log.info("=== SERVICE INIT START ===")
        self.config = config
        self.device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
        log.info(f"Using device: {self.device} | Model: {config.model_name}")

        minio_store = MinioModelStore(self.config)
        model_path, labels_data = minio_store.download_model()

        self.model = load_model(model_path, self.device, self.config)
        self.config.load_model_metadata(labels_data)
        
        log.info("=== MODEL + LABELS LOADED ===")
        self.engine = InferenceEngine(self.model, self.config.model_classes, self.config, self.device)
        self.executor = ThreadPoolExecutor(max_workers=self.config.max_workers)

        self.connection = None
        self.channel = None

        log.info("=== SERVICE READY ===")

    def callback(self, ch: Channel, method: Basic.Deliver, properties: BasicProperties, body: bytes):
        image_id = "unknown"
        try:
            msg = json.loads(body)
            log.info(f"Received message keys: {list(msg.keys())}")

            image_id = msg.get("id", "unknown")
            image = msg.get("image")
            log.info(f"Perform inference for image_id: {image_id}")

            if not image:
                raise ValueError("Missing image field")

            log.info(f"Performing preprocessing on image_id {image_id} ...")
            tensor = self.engine.preprocess(image)
            log.info(f"Running inference for image_id {image_id} ...")
            result = self.executor.submit(self.engine.run, tensor, image_id).result()
            log.info(f"Inference for image_id {image_id} completed: {result.prediction}")

            result_dict = {
                "imageId": image_id,
                "label": result.prediction
            }

            log.info(f"Publishing result for image_id {image_id} to queue {self.config.queue_result}")
            ch.basic_publish(
                exchange="",
                routing_key=self.config.queue_result,
                body=json.dumps(result_dict)
            )
            ch.basic_ack(delivery_tag=method.delivery_tag)
            log.info(f"Message delivered for image_id {image_id}")
            log.info(f"=== OK {image_id}: {result.prediction} ===")

        except Exception as e:
            log.error(f"=== ERROR {image_id}: {e}")
            ch.basic_nack(delivery_tag=method.delivery_tag, requeue=False)

    def connect_rabbitmq(self):
        """ Connect to RabbitMQ with retries """
        credentials = PlainCredentials(self.config.rabbitmq_user, self.config.rabbitmq_pass)
        params = ConnectionParameters(
            host=self.config.rabbitmq_host,
            port=self.config.rabbitmq_port,
            credentials=credentials,
            heartbeat=600,
            blocked_connection_timeout=300
        )

        max_retries = 30
        for attempt in range(max_retries):
            try:
                log.info(f"=== CONNECTING TO RABBITMQ - ATTEMPT {attempt + 1} of {max_retries} ===")
                log.info(f"Config - Host: {self.config.rabbitmq_host}:{self.config.rabbitmq_port}")
                log.info(f"Config - User: {self.config.rabbitmq_user}")
                log.info(f"Config - Queues: request={self.config.queue_request}, result={self.config.queue_result}")

                self.connection = BlockingConnection(params)
                self.channel = self.connection.channel()
                self.channel.queue_declare(queue=self.config.queue_request, durable=True)
                self.channel.basic_qos(prefetch_count=self.config.prefetch_count)

                log.info(f"=== CONNECTING TO RABBITMQ SUCCESSFUL ===")
                queue_state = self.channel.queue_declare(queue=self.config.queue_request, passive=True)
                log.info(
                    f"Queue '{self.config.queue_request}': {queue_state.method.message_count} msgs, {queue_state.method.consumer_count} consumers")

                self.channel.basic_consume(self.config.queue_request, self.callback)
                log.info("Consumer registered - starting consume ...")
                self.channel.start_consuming()
            except AMQPConnectionError as e:
                log.error(f"=== CONNECTION FAILED (attempt {attempt + 1}): {type(e).__name__}: {str(e)} ===")
                if attempt < max_retries - 1:
                    log.info("Retrying in 5 seconds ...")
                    time.sleep(5)
            except Exception as e:
                log.error(f"=== UNEXPECTED ERROR: {type(e).__name__}: {str(e)} ===")
                raise

        raise RuntimeError("Failed to connect to RabbitMQ after several retries")

    def shutdown(self):
        log.info("Shutting down gracefully ...")
        self.executor.shutdown(wait=True)
        if self.channel:
            self.channel.stop_consuming()
        if self.connection and not self.connection.is_closed:
            self.connection.close()


def signal_handler(sig, frame):
    global service
    if service:
        service.shutdown()
    sys.exit(0)


if __name__ == "__main__":
    config = Config()
    service = InferenceService(config)

    signal.signal(signal.SIGINT, signal_handler)
    signal.signal(signal.SIGTERM, signal_handler)

    try:
        service.connect_rabbitmq()
    except KeyboardInterrupt:
        log.info("KeyboardInterrupt received")
    finally:
        log.info("Stopping service ...")
        service.shutdown()
