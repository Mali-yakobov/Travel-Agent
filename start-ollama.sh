#!/bin/bash
# ─────────────────────────────────────────────────────────────────────────────
#  start-ollama.sh
#  Sets up and starts the full Ollama + LiteLLM + Spring Boot stack.
#
#  Run once to install, then just use it to start everything.
# ─────────────────────────────────────────────────────────────────────────────

set -euo pipefail

OLLAMA_MODEL="${OLLAMA_MODEL:-llama3.2}"
LITELLM_PORT="${LITELLM_PORT:-4000}"
APP_PORT="${APP_PORT:-8080}"

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; CYAN='\033[0;36m'; NC='\033[0m'
ok()   { echo -e "${GREEN}✓${NC} $*"; }
warn() { echo -e "${YELLOW}⚠${NC}  $*"; }
err()  { echo -e "${RED}✗${NC}  $*"; }
step() { echo -e "\n${CYAN}──${NC} $*"; }

# ── 1. Install Ollama ─────────────────────────────────────────────────────────
step "Checking Ollama installation..."
if command -v ollama &>/dev/null; then
    ok "Ollama already installed: $(ollama --version 2>&1 | head -1)"
else
    warn "Ollama not found. Installing via Homebrew..."
    if ! command -v brew &>/dev/null; then
        err "Homebrew not found. Install it first: https://brew.sh"
        exit 1
    fi
    brew install ollama
    ok "Ollama installed"
fi

# ── 2. Pull model ─────────────────────────────────────────────────────────────
step "Checking model: ${OLLAMA_MODEL}..."
if ollama list 2>/dev/null | grep -q "^${OLLAMA_MODEL}"; then
    ok "Model '${OLLAMA_MODEL}' already pulled"
else
    warn "Pulling model '${OLLAMA_MODEL}' (this may take several minutes / ~4-8 GB)..."
    ollama pull "${OLLAMA_MODEL}"
    ok "Model '${OLLAMA_MODEL}' ready"
fi

# ── 3. Start Ollama server ────────────────────────────────────────────────────
step "Starting Ollama server on :11434..."
if pgrep -x "ollama" &>/dev/null; then
    ok "Ollama is already running"
else
    ollama serve &>/tmp/ollama.log &
    OLLAMA_PID=$!
    sleep 2
    if kill -0 "$OLLAMA_PID" 2>/dev/null; then
        ok "Ollama started (PID=$OLLAMA_PID), logs: /tmp/ollama.log"
    else
        err "Ollama failed to start. Check /tmp/ollama.log"
        exit 1
    fi
fi

# ── 4. Load .env ──────────────────────────────────────────────────────────────
step "Loading environment variables..."
if [ -f .env ]; then
    set -a
    # shellcheck disable=SC1091
    source .env
    set +a
    ok "Loaded .env"
else
    warn ".env not found — using defaults"
fi

# ── 5. Start LiteLLM ──────────────────────────────────────────────────────────
step "Starting LiteLLM proxy on :${LITELLM_PORT}..."
if curl -sf "http://localhost:${LITELLM_PORT}/health" &>/dev/null; then
    ok "LiteLLM is already running"
else
    if [ -d "venv" ]; then
        source venv/bin/activate
    fi
    if ! command -v litellm &>/dev/null; then
        warn "LiteLLM not found — installing..."
        pip install 'litellm[proxy]' --quiet
        ok "LiteLLM installed"
    fi
    litellm --config litellm-config.yaml --port "${LITELLM_PORT}" &>/tmp/litellm.log &
    LITELLM_PID=$!
    echo "Waiting for LiteLLM to be ready..."
    for i in $(seq 1 15); do
        sleep 1
        if curl -sf "http://localhost:${LITELLM_PORT}/health" &>/dev/null; then
            ok "LiteLLM ready (PID=$LITELLM_PID), logs: /tmp/litellm.log"
            break
        fi
        if [ "$i" -eq 15 ]; then
            err "LiteLLM did not start in 15s. Check /tmp/litellm.log"
            exit 1
        fi
    done
fi

# ── 6. Start Spring Boot ──────────────────────────────────────────────────────
step "Starting Spring Boot app on :${APP_PORT}..."
echo ""
echo "  Stack running:"
echo "    Ollama      → http://localhost:11434"
echo "    LiteLLM     → http://localhost:${LITELLM_PORT}"
echo "    App         → http://localhost:${APP_PORT}"
echo "    Dashboard   → http://localhost:${APP_PORT}/dashboard"
echo ""
mvn spring-boot:run
