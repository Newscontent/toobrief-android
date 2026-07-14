FROM node:22-alpine AS admin-ui-builder
ARG GITHUB_TOKEN
ARG API_DASHBOARD_REPO=https://github.com/Newscontent/api-dashboard.git
ARG API_DASHBOARD_REF=main
WORKDIR /build
RUN apk add --no-cache git
RUN if [ -n "$GITHUB_TOKEN" ]; then \
      git clone --depth 1 --branch "$API_DASHBOARD_REF" \
        "https://${GITHUB_TOKEN}@github.com/Newscontent/api-dashboard.git" . ; \
    else \
      git clone --depth 1 --branch "$API_DASHBOARD_REF" "$API_DASHBOARD_REPO" . ; \
    fi
RUN npm ci && npm run build

FROM python:3.12-slim

WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends \
    libpq-dev gcc ffmpeg \
    && rm -rf /var/lib/apt/lists/*

COPY api/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY api/ .
COPY --from=admin-ui-builder /build/dist ./static/admin

EXPOSE 8000

CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
