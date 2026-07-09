# Travel Agent System - Setup Guide

## Quick Start

### 1. Configure API Keys

Edit the `.env` file and add your actual API keys:

```bash
# Required: Add your OpenAI API key
OPENAI_API_KEY=sk-proj-xxxxxxxxxxxxx

# Optional: Add Anthropic key if using Claude
ANTHROPIC_API_KEY=sk-ant-xxxxxxxxxxxxx
```

### 2. Install LiteLLM (one-time setup)

```bash
pip install 'litellm[proxy]'
```

### 3. Start LiteLLM Proxy

In one terminal:
```bash
./start-litellm.sh
```

Wait until you see: `LiteLLM Proxy running on http://0.0.0.0:4000`

### 4. Start the Application

In another terminal:
```bash
./start-app.sh
```

### 5. Access the Application

- **Main App**: http://localhost:8080
- **Health Check**: http://localhost:8080/actuator/health
- **Metrics**: http://localhost:8080/actuator/prometheus
- **LiteLLM**: http://localhost:4000

## Manual Setup (Alternative)

If you prefer to run commands manually:

### Terminal 1 - Start LiteLLM:
```bash
export OPENAI_API_KEY=your-key
litellm --config litellm-config.yaml --port 4000
```

### Terminal 2 - Start Spring Boot:
```bash
export LITELLM_BASE_URL=http://localhost:4000
export LITELLM_API_KEY=sk-1234
mvn spring-boot:run
```

## Troubleshooting

### LiteLLM won't start
- Make sure you've installed it: `pip install 'litellm[proxy]'`
- Check that port 4000 is not in use: `lsof -i :4000`
- Verify your API keys are set in `.env`

### Application can't connect to LiteLLM
- Ensure LiteLLM is running: `curl http://localhost:4000/health`
- Check `LITELLM_BASE_URL` is set correctly in `.env`
- Verify `LITELLM_API_KEY` matches the `master_key` in `litellm-config.yaml`

### Port conflicts
- Change Spring Boot port: Add `SERVER_PORT=8081` to `.env`
- Change LiteLLM port: Edit `start-litellm.sh` and change `--port 4000`

## Configuration Files

- **`.env`** - Environment variables and API keys
- **`litellm-config.yaml`** - LiteLLM proxy configuration
- **`src/main/resources/application.yml`** - Spring Boot configuration

## Agent Configuration

The system includes 5 AI agents:
- **FlightAgent** - Searches and suggests flights
- **HotelAgent** - Finds accommodations
- **ActivityAgent** - Recommends activities
- **ItineraryAgent** - Creates detailed itineraries
- **OrchestratorAgent** - Coordinates all agents

All agents are configured in `application.yml` and route through LiteLLM for governance and cost tracking.
