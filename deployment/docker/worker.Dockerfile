FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

WORKDIR /app

COPY requirements.txt /app/requirements.txt
RUN pip install --no-cache-dir --upgrade pip \
    && pip install --no-cache-dir -r /app/requirements.txt

COPY . /app

RUN useradd --create-home --uid 10001 appuser
USER 10001

CMD ["sh", "-c", "if [ -z \"${WORKER_COMMAND:-}\" ]; then echo 'Set WORKER_COMMAND to the backend worker entrypoint.' >&2; exit 64; fi; exec sh -c \"$WORKER_COMMAND\""]
