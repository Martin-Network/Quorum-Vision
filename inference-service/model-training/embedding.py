import torch
import torch.nn as nn
import json

CLASS_LABELS = [
    "egyptian_cat", "jaguar", "lynx", "persian_cat", "siamese_cat", "tabby_cat", "tiger"
]

BEST_MODEL_PATH = "best_catcnn.pth"

if torch.cuda.is_available():
    device = torch.device("cuda")
else:
    device = torch.device("cpu")
print("Using device:", device)

def same_pad_2d(kernel_size, stride=1):
    if isinstance(kernel_size, int):
        k = kernel_size
    else:
        k = kernel_size[0]

    if stride == 1:
        return k // 2
    elif stride == 2:
        return (k - 1) // 2
    else:
        raise ValueError("Only stride 1 or 2 supported.")

class ResidualBlock(nn.Module):
    def __init__(self):
        super().__init__()

        # Keep conv1 WITHOUT bias (followed by BN)
        self.conv1 = nn.Conv2d(
            32, 32, kernel_size=5, stride=1,
            padding=same_pad_2d(5, 1),
            bias=False,
        )
        self.bn1 = nn.BatchNorm2d(32)
        self.prelu1 = nn.PReLU(num_parameters=1, init=0.2)

        # CHANGE: Add bias=True to conv2 (NOT followed by BN)
        self.conv2 = nn.Conv2d(
            32, 32, kernel_size=3, stride=2,
            padding=same_pad_2d(3, 2),
            bias=True,  # ← Change to True
        )
        self.prelu2 = nn.PReLU(num_parameters=1, init=0.2)

        # Keep conv3 WITHOUT bias (followed by BN)
        self.conv3 = nn.Conv2d(
            32, 32, kernel_size=3, stride=1,
            padding=same_pad_2d(3, 1),
            bias=False,
        )
        self.bn3 = nn.BatchNorm2d(32)
        self.prelu3 = nn.PReLU(num_parameters=1, init=0.2)

        # CHANGE: Add bias=True to residual (NOT followed by BN)
        self.residual = nn.Conv2d(
            32, 32, kernel_size=1, stride=2,
            padding=0,
            bias=True,  # ← Change to True
        )

    def forward(self, x):
        identity = self.residual(x)

        out = self.conv1(x)
        out = self.bn1(out)
        out = self.prelu1(out)

        out = self.conv2(out)
        out = self.prelu2(out)

        out = self.conv3(out)
        out = self.bn3(out)
        out = self.prelu3(out)

        out = out + identity
        return out


class CatCNN(nn.Module):
    def __init__(self, num_classes=7):
        super().__init__()

        # Initial conv: in_ch=3, out_ch=32, k=7×7, stride=2
        self.conv0 = nn.Conv2d(
            in_channels=3,
            out_channels=32,
            kernel_size=7,
            stride=2,
            padding=same_pad_2d(7, 2),
            bias=False,  # followed by BatchNorm
        )
        self.bn0 = nn.BatchNorm2d(32)
        self.prelu0 = nn.PReLU(num_parameters=1, init=0.2)

        # MaxPool2d: k=3×3, stride=2, with padding to half spatial size
        self.pool = nn.MaxPool2d(kernel_size=3, stride=2, padding=same_pad_2d(3, 2))

        # Three repeated residual blocks (dashed box 3×)
        self.block1 = ResidualBlock()
        self.block2 = ResidualBlock()
        self.block3 = ResidualBlock()

        # AvgPool2d: k=7×7, stride=1, no special padding rule
        self.avg_pool = nn.AvgPool2d(kernel_size=7, stride=1)

        # Final fully connected layer: 32 channels → 7 classes
        self.fc = nn.Linear(32, num_classes)

    def forward(self, x):
        x = self.conv0(x)
        x = self.bn0(x)
        x = self.prelu0(x)

        x = self.pool(x)

        x = self.block1(x)
        x = self.block2(x)
        x = self.block3(x)

        x = self.avg_pool(x)  # [B, 32, 1, 1] if spatial size is 7×7
        x = torch.flatten(x, 1)  # [B, 32]
        x = self.fc(x)
        return x


print(f"Using {len(CLASS_LABELS)} classes: {CLASS_LABELS}")
assert len(CLASS_LABELS) == 7, "Must be 7 classes"

# Load best trained model
model = CatCNN(num_classes=7).to(device)
model.load_state_dict(torch.load(BEST_MODEL_PATH, map_location=device))
model.eval()
print(f"Loaded best model from {BEST_MODEL_PATH}")

# Create example input for tracing (matches inference: 1,3,224,224)
example_input = torch.randn(1, 3, 224, 224).to(device)

# Trace to TorchScript
print("Tracing model...")
traced_model = torch.jit.trace(model, example_input)

# Freeze for production
print("Freezing...")
frozen_model = torch.jit.freeze(traced_model)

print("Exporting production artifacts...")

# Export core TorchScript model (perfect as-is)
TS_MODEL_PATH = "catcnn_torchscript.pt"
torch.jit.save(frozen_model, TS_MODEL_PATH)
print(f"Saved TorchScript model: {TS_MODEL_PATH}")

# Export class labels (string lookup for inference)
LABELS_JSON_PATH = "catcnn_torchscript.json"
with open(LABELS_JSON_PATH, "w") as f:
    json.dump({
        "num_classes": len(CLASS_LABELS),
        "labels": CLASS_LABELS
    }, f, indent=2)
print(f"Saved metadata: {LABELS_JSON_PATH}")

# Verify model works
test_model = torch.jit.load(TS_MODEL_PATH, map_location=device)
print("Verification:")
print(f"  Model type: {type(test_model)}")
print(f"  Shape OK: {test_model(example_input).shape}")

print(f"\n✅ For MinIO Upload: {TS_MODEL_PATH} + {LABELS_JSON_PATH}")
