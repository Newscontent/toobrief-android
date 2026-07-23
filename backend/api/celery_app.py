"""Celery application for background ingest workers."""

import os

from celery import Celery

broker_url = os.getenv(
    "CELERY_BROKER_URL", os.getenv("REDIS_URL", "redis://redis:6379/0")
)
result_backend = os.getenv("CELERY_RESULT_BACKEND", broker_url)
ingest_minutes = max(1, int(os.getenv("INGEST_INTERVAL_MINUTES", "3")))

celery_app = Celery(
    "trusted_news",
    broker=broker_url,
    backend=result_backend,
    include=["tasks"],
)

celery_app.conf.update(
    task_serializer="json",
    accept_content=["json"],
    result_serializer="json",
    timezone="UTC",
    enable_utc=True,
    worker_prefetch_multiplier=1,
    task_acks_late=True,
)

celery_app.conf.beat_schedule = {
    "ingest-all-sources": {
        "task": "tasks.run_ingest",
        "schedule": float(ingest_minutes * 60),
    },
    "publish-raw-articles": {
        "task": "tasks.publish_pending_raw",
        "schedule": 120.0,
    },
    "recompute-rank-scores": {
        "task": "tasks.recompute_rankings",
        "schedule": 900.0,
    },
    "process-pending-videos": {
        "task": "tasks.process_pending_videos",
        "schedule": 300.0,
    },
    "auto-approve-stale-pending": {
        "task": "tasks.auto_approve_stale_pending",
        "schedule": 1800.0,
    },
    "send-scheduled-digests": {
        "task": "tasks.send_scheduled_digests",
        "schedule": 300.0,
    },
}
