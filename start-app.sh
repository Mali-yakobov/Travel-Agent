#!/bin/bash

# Start Travel Agent System Application
# This script loads environment variables and starts the Spring Boot application

echo "Starting Travel Agent System..."
echo ""

# Load environment variables from .env file
if [ -f .env ]; then
    export $(cat .env | grep -v '^#' | xargs)
    echo "✓ Loaded environment variables from .env"
else
    echo "⚠ Warning: .env file not found, using default values"
fi

# Check if LiteLLM is running
echo ""
echo "Checking if LiteLLM is running on ${LITELLM_BASE_URL:-http://localhost:4000}..."
if curl -s "${LITELLM_BASE_URL:-http://localhost:4000}/health" > /dev/null 2>&1; then
    echo "✓ LiteLLM is running"
else
    echo "❌ LiteLLM is not running"
    echo "Please start LiteLLM first: ./start-litellm.sh"
    echo ""
    read -p "Do you want to continue anyway? (y/n) " -n 1 -r
    echo
    if [[ ! $REPLY =~ ^[Yy]$ ]]; then
        exit 1
    fi
fi

echo ""
echo "Starting Spring Boot application on port 8080..."
echo ""

# Start the Spring Boot application
mvn spring-boot:run
