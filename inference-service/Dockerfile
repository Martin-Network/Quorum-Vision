FROM python:3.11-slim

WORKDIR /app/src
COPY src/ .
COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt

# Create /tmp/models directory with appropriate permissions
RUN mkdir -p /tmp/models && chmod 755 /tmp/models

HEALTHCHECK --interval=15s --timeout=5s --start-period=15s \
  CMD test -f /tmp/models/catbreed_model.pth || exit 1

ENV PYTHONPATH=/app/src
CMD ["python", "main.py"]
