FROM python:3.11-slim

WORKDIR /app
COPY upload_model.py .
RUN pip install --no-cache-dir minio

CMD ["python", "upload_model.py", "/weights"]
