import logging

import torch

from config import Config

log = logging.getLogger(__name__)


def load_model(model_path: str, device: torch.device, config: Config):
    model = torch.jit.load(model_path, map_location=device)
    model.eval()
    log.info(f"TorchScript model loaded: {model_path}")
    return model
