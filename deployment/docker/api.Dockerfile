FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PORT=8000

WORKDIR /app

COPY requirements.txt /app/requirements.txt
RUN pip install --no-cache-dir --upgrade pip \
    && pip install --no-cache-dir -r /app/requirements.txt \
    && pip install --no-cache-dir uvicorn

COPY . /app

RUN useradd --create-home --uid 10001 appuser
USER 10001

EXPOSE 8000

CMD ["sh", "-c", "exec uvicorn \"${APP_MODULE:-main:app}\" --host 0.0.0.0 --port \"${PORT:-8000}\""]
