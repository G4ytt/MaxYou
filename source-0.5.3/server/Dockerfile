FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt .
RUN python -m pip install --no-cache-dir --disable-pip-version-check --require-hashes --only-binary=:all: -r requirements.txt
COPY registry.py service.py cloud.py ./
EXPOSE 8080
CMD ["python", "-B", "-u", "cloud.py"]
