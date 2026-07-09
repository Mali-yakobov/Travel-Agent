#!/bin/bash

# Start LiteLLM Script
# This script starts the LiteLLM proxy server with the configuration file

echo "Starting LiteLLM proxy server..."
echo "Make sure you have set your API keys in .env file"
echo ""

# Load environment variables from .env file
if [ -f .env ]; then
    export $(cat .env | grep -v '^#' | xargs)
    echo "✓ Loaded environment variables from .env"
else
    echo "⚠ Warning: .env file not found"
fi

# Activate virtual environment
if [ -d "venv" ]; then
    source venv/bin/activate
    echo "✓ Activated virtual environment"
else
    echo "⚠ Warning: Virtual environment not found"
fi

# Check if litellm is installed
if ! command -v litellm &> /dev/null; then
    echo "❌ LiteLLM is not installed"
    echo "Install it with: pip install 'litellm[proxy]'"
    exit 1
fi

echo "✓ LiteLLM is installed"
echo ""
echo "Starting LiteLLM on port 4000..."
echo "Configuration file: litellm-config.yaml"
echo ""

# Start LiteLLM with config file
litellm --config litellm-config.yaml --port 4000 --detailed_debug

# Alternative: Start without config (simpler, but less features)
# litellm --port 4000
