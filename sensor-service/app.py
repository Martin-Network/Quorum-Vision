import asyncio
import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI

from sensor_service import get_sensor_service

log = logging.getLogger("sensor")
logging.basicConfig(level=logging.INFO)

@asynccontextmanager
async def lifespan(app: FastAPI):
    # Startup: Initialize sensor service
    sensor_service = None
    task = None
    try:
        log.info("Starting sensor service...")
        sensor_service = get_sensor_service()
        
        # Start background task for continuous operation
        task = asyncio.create_task(sensor_service.run_continuous())
        log.info("Sensor service started successfully")
    except Exception as e:
        log.error(f"Failed to start sensor service: {e}", exc_info=True)
        raise
    
    yield
    
    # Shutdown: Stop sensor service
    log.info("Shutting down sensor service...")
    try:
        if sensor_service:
            sensor_service.stop()
        if task:
            task.cancel()
            try:
                await task
            except asyncio.CancelledError:
                log.debug("Background task cancelled successfully")
            except Exception as e:
                log.warning(f"Error waiting for task cancellation: {e}")
        
        if sensor_service:
            sensor_service.disconnect_mqtt()
        log.info("Sensor service shut down successfully")
    except Exception as e:
        log.error(f"Error during sensor service shutdown: {e}", exc_info=True)


app = FastAPI(
    title="Sensor Service",
    version="0.1.0",
    description="Sensor service for capturing images and publishing events via MQTT",
    lifespan=lifespan,
)