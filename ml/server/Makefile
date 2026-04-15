IMAGE ?= deception-infer:latest

.PHONY: build push build-push gcr-build gcr-push

build:
	docker build -t $(IMAGE) -f Dockerfile .

push:
	docker push $(IMAGE)

build-push: build push

gcr-build:
	@if [ -z "$(GCP_PROJECT_ID)" ]; then \
		echo "GCP_PROJECT_ID not set"; exit 1; \
	fi
	docker build -t gcr.io/$(GCP_PROJECT_ID)/deception-infer:latest -f Dockerfile .

gcr-push: gcr-build
	docker push gcr.io/$(GCP_PROJECT_ID)/deception-infer:latest
