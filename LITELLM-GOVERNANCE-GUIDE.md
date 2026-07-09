# LiteLLM Governance Features - Verification Guide

## 🎯 How to See LiteLLM Governance in Action

---

## 1. 🌐 LiteLLM Web Dashboard

**Access the built-in UI:**
```
http://localhost:4000/ui
```

**What you'll see:**
- ✅ All registered models (gpt-4, gpt-3.5-turbo, claude-3-sonnet)
- ✅ Real-time request logs
- ✅ Cost tracking per model
- ✅ Performance metrics
- ✅ Model health status (healthy/unhealthy)

---

## 2. 📡 All Requests Route Through LiteLLM

### A. Verify in Java Code

**File:** `src/main/java/com/travelagent/gateway/LiteLLMGateway.java`

```java
WebClient client = webClientBuilder
    .baseUrl(config.getBaseUrl())  // http://localhost:4000
    .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + config.getApiKey())
    .build();

return client.post()
    .uri("/v1/chat/completions")  // ← ALL requests go through LiteLLM
    .bodyValue(request)
    .retrieve()
    .bodyToMono(AgentResponse.class);
```

**Key Point:** Your Java app NEVER calls OpenAI directly - everything goes through LiteLLM!

### B. Watch Real-Time Request Routing

**Terminal 1:** Watch LiteLLM logs
```bash
tail -f ~/.cursor/projects/Users-mali-perlman-travel-agent-system/terminals/207772.txt
```

**Terminal 2:** Make a test request
```bash
curl http://localhost:8080
```

**You'll see in LiteLLM logs:**
```
POST /v1/chat/completions
model: gpt-3.5-turbo
Authorization: Bearer sk-1234
→ Routing to OpenAI
← Response: 200 OK
tokens: 345
cost: $0.00345
```

---

## 3. 🎛️ Centralized Model Management

### View Configured Models

```bash
curl http://localhost:4000/models -H "Authorization: Bearer sk-1234"
```

**Response:**
```json
{
  "data": [
    {"id": "gpt-4", "object": "model", "owned_by": "openai"},
    {"id": "gpt-3.5-turbo", "object": "model", "owned_by": "openai"},
    {"id": "claude-3-sonnet", "object": "model", "owned_by": "anthropic"}
  ]
}
```

### Configuration File: `litellm-config.yaml`

```yaml
model_list:
  - model_name: gpt-4
    litellm_params:
      model: gpt-4
      api_key: os.environ/OPENAI_API_KEY
      
  - model_name: gpt-3.5-turbo
    litellm_params:
      model: gpt-3.5-turbo
      api_key: os.environ/OPENAI_API_KEY
  
  - model_name: claude-3-sonnet
    litellm_params:
      model: claude-3-sonnet-20240229
      api_key: os.environ/ANTHROPIC_API_KEY

general_settings:
  master_key: sk-1234  # Your app authenticates with this
```

**Benefits:**
- ✅ Single place to manage all models
- ✅ Switch providers without code changes
- ✅ Add/remove models via config
- ✅ Different API keys per provider

---

## 4. 🔌 Unified API for Multiple Providers

### The Power of LiteLLM

**Your Java code stays the same regardless of provider:**

```java
// This works for OpenAI
AgentRequest request = AgentRequest.builder()
    .model("gpt-4")
    .messages(messages)
    .build();

// This works for Anthropic (Claude)
AgentRequest request = AgentRequest.builder()
    .model("claude-3-sonnet")  // ← Just change the model name!
    .messages(messages)
    .build();

// This works for Azure OpenAI
AgentRequest request = AgentRequest.builder()
    .model("azure/gpt-4")  // ← Same code structure!
    .messages(messages)
    .build();
```

**LiteLLM handles:**
- ✅ Provider-specific API formats
- ✅ Authentication differences
- ✅ Rate limiting
- ✅ Error handling
- ✅ Retry logic

---

## 5. 🔍 Live Demonstration Commands

### Check Model Health
```bash
curl http://localhost:4000/health \
  -H "Authorization: Bearer sk-1234" | jq .
```

**Shows:**
- Healthy endpoints
- Unhealthy endpoints
- Error messages
- Model availability

### Test Model Routing
```bash
curl http://localhost:4000/v1/chat/completions \
  -H "Authorization: Bearer sk-1234" \
  -H "Content-Type: application/json" \
  -d '{
    "model": "gpt-3.5-turbo",
    "messages": [{"role": "user", "content": "Hello"}],
    "max_tokens": 10
  }'
```

### View LiteLLM Metrics
```bash
curl http://localhost:4000/metrics \
  -H "Authorization: Bearer sk-1234"
```

**Returns:**
- Request count per model
- Average latency
- Error rates
- Token usage

---

## 6. 📊 Verify Governance in Application Logs

### Watch Spring Boot Logs

**Look for these log entries:**

```
DEBUG c.t.gateway.LiteLLMGateway : Sending request to LiteLLM: model=gpt-3.5-turbo
DEBUG c.t.gateway.LiteLLMGateway : Received response: id=chatcmpl-xyz, tokens=345
DEBUG c.t.governance.PolicyEnforcer : Policy validation passed. Applied policies: [model-whitelist, token-limit, content-filtering]
DEBUG c.t.governance.CostTracker : Recorded cost $0.00345 for user123
```

**This proves:**
1. ✅ Request went through LiteLLM gateway
2. ✅ Policy enforcement happened
3. ✅ Cost tracking is active
4. ✅ Governance layer is working

---

## 7. 🎬 Complete Demo Flow

### Step 1: Open LiteLLM Dashboard
```
http://localhost:4000/ui
```

### Step 2: Make a Travel Request
```
http://localhost:8080
```
Enter: "Plan a trip to Paris"

### Step 3: Watch the Flow

**In LiteLLM Dashboard you'll see:**
1. New request appears
2. Model: gpt-3.5-turbo (for agents)
3. Model: gpt-4 (for orchestrator)
4. Tokens consumed
5. Cost calculated
6. Response time

**In Spring Boot logs you'll see:**
1. Request sent to LiteLLM
2. Policy validation
3. Cost tracking
4. Tracing data

### Step 4: Check Governance APIs

```bash
# View costs
curl http://localhost:8080/api/governance/costs/user123

# View traces
curl http://localhost:8080/api/governance/traces

# View LiteLLM health
curl http://localhost:4000/health -H "Authorization: Bearer sk-1234"
```

---

## 8. 🎯 Key Points to Highlight in Demo

### 1. **All Traffic Goes Through LiteLLM**
- No direct calls to OpenAI/Anthropic
- Single authentication point
- Centralized logging

### 2. **Model Abstraction**
```
Your App → LiteLLM → OpenAI/Anthropic/Azure
```
- Change providers without code changes
- Load balancing across providers
- Fallback strategies

### 3. **Governance Features**

**In LiteLLM:**
- Request routing
- Model management
- Cost tracking
- Rate limiting

**In Your App:**
- Policy enforcement (model whitelist, token limits)
- Cost budgets (daily/monthly)
- Sandbox enforcement
- Distributed tracing

### 4. **Production Benefits**
- ✅ No vendor lock-in
- ✅ A/B testing different models
- ✅ Cost optimization
- ✅ Compliance & audit trails
- ✅ Failure isolation

---

## 9. 🔧 Troubleshooting

### LiteLLM Not Responding?
```bash
# Check if running
ps aux | grep litellm

# Restart if needed
cd travel-agent-system
source venv/bin/activate
litellm --config litellm-config.yaml --port 4000
```

### Can't Access Dashboard?
```bash
# Verify port is open
curl http://localhost:4000/health -H "Authorization: Bearer sk-1234"
```

### Not Seeing Requests?
```bash
# Check application.yml
LITELLM_BASE_URL=http://localhost:4000  # Must match

# Check Java logs
tail -f <spring-boot-terminal>
```

---

## 10. 📸 Screenshots for Presentation

When you present, capture:

1. **LiteLLM Dashboard** (http://localhost:4000/ui)
   - Models configured
   - Request logs
   - Cost metrics

2. **Travel App** (http://localhost:8080)
   - Submit travel request
   - Show multi-agent coordination

3. **Governance APIs**
   ```bash
   curl http://localhost:8080/api/governance/costs/user123
   curl http://localhost:8080/api/governance/traces
   ```

4. **LiteLLM Config** (`litellm-config.yaml`)
   - Multiple models
   - Different providers
   - Centralized management

5. **Java Gateway Code** (`LiteLLMGateway.java`)
   - Show single integration point
   - Unified API calls

---

## Summary: What Makes This Governance?

### Traditional Approach (Without LiteLLM):
```
App → OpenAI API (hardcoded)
❌ Vendor lock-in
❌ Duplicate code for each provider
❌ No centralized control
❌ Hard to track costs
```

### With LiteLLM Governance:
```
App → LiteLLM Gateway → Multiple Providers
✅ Single integration point
✅ Provider-agnostic
✅ Centralized policies
✅ Cost tracking
✅ Model management
✅ Rate limiting
✅ Audit trails
```

**This is production-grade AI application architecture!** 🚀
