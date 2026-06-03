import base64
import io
from PIL import Image
import torch
import torch.nn.functional as F
from dataclasses import dataclass
from typing import Dict, Any, List
from torchvision import transforms

from config import Config

@dataclass
class InferenceResult:
    image_id: str
    prediction: str
    confidence: float
    class_id: int
    all_probs: List[float]
    metadata: Dict[str, Any]

class InferenceEngine:
    def __init__(self, model, model_classes: List[str], config: Config, device=None):
        self.model = model
        self.model_classes = model_classes
        self.config = config

        # Device handling
        if device is not None:
            self.device = device
        elif hasattr(self.model, 'parameters') and list(self.model.parameters()):
            self.device = next(self.model.parameters()).device
        else:
            self.device = torch.device('cpu')

        self.model = self.model.to(self.device)

        # Test transforms from training code
        self.test_transform = transforms.Compose([
            transforms.Resize(224),
            transforms.CenterCrop(224),
            transforms.ToTensor(),
            transforms.Normalize(
                mean=[0.5071, 0.4867, 0.4408],
                std=[0.2675, 0.2565, 0.2761],
            )
        ])

    def preprocess(self, image_b64: str) -> torch.Tensor:
        """ Test transforms matching training """
        image_data = base64.b64decode(image_b64)
        image = Image.open(io.BytesIO(image_data)).convert('RGB')
        tensor = self.test_transform(image).unsqueeze(0).to(self.device)
        return tensor

    def run(self, image_tensor: torch.Tensor, image_id: str) -> InferenceResult:
        with torch.no_grad():
            logits = self.model(image_tensor)
            probs = F.softmax(logits, dim=1)[0]
            conf, class_id = torch.max(probs, 0)
            prediction = self.model_classes[class_id]
            return InferenceResult(
                image_id=image_id,
                prediction=prediction,
                confidence=float(conf),
                class_id=int(class_id),
                all_probs=probs.cpu().numpy().tolist(),
                metadata={"logits": logits[0].cpu().numpy().tolist()}
            )
