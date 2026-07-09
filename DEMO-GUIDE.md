# Travel Agent System - Demo Guide
## Multi-Agent System with LiteLLM/AgentGateway Governance Layer

This demo showcases a production-ready multi-agent travel planning system with comprehensive governance features.

---

## 🏗️ Architecture Overview

### Multi-Agent System
- **5 Specialized AI Agents**:
  - `FlightAgent` - Flight search and recommendations (GPT-3.5-turbo)
  - `HotelAgent` - Hotel suggestions (GPT-3.5-turbo)
  - `ActivityAgent` - Activities and attractions (GPT-3.5-turbo)
  - `ItineraryAgent` - Detailed itinerary planning (GPT-4)
  - `OrchestratorAgent` - Coordinates all agents (GPT-4)

### LiteLLM/AgentGateway Integration
- All LLM requests route through LiteLLM proxy on port 4000
- Unified API for multiple LLM providers (OpenAI, Anthropic, Azure)
- Centralized authentication and model management

---

## 🎯 Feature Demonstrations

### 1. ✅ Multi-Agent Coordination

**Location**: `src/main/java/com/travelagent/agent/OrchestratorAgent.java`

**Demo Steps**:
1. Submit travel request at: http://localhost:8080
2. Enter: "I want to visit Tokyo for 5 days in July"
3. **Observe**: Orchestrator coordinates 4 agents in parallel
4. **Show**: Each agent has specialized prompts and responsibilities

**Key Code**:
```java
// OrchestratorAgent coordinates multiple agents
Mono.zip(
    flightAgent.suggestFlights(...),
    hotelAgent.suggestHotels(...),
    activityAgent.suggestActivities(...),
    itineraryAgent.createItinerary(...)
)
```

---

### 2. 💰 Cost Controls

**Location**: `src/main/java/com/travelagent/governance/CostTracker.java`

**Demo Steps**:
1. Make several travel requests
2. Check cost tracking: http://localhost:8080/api/governance/costs/user123

**Response Example**:
```json
{
  "dailyCost": 0.0234,
  "monthlyCost": 0.0234,
  "dailyLimit": 50.0,
  "monthlyLimit": 500.0,
  "dailyUsagePercentage": 0.0468,
  "monthlyUsagePercentage": 0.00468
}
```

**Configuration** (`application.yml`):
```yaml
governance:
  cost:
    max-per-request: 1.0
    max-per-user-daily: 50.0
    max-per-user-monthly: 500.0
    alert-threshold: 0.8
```

**Features**:
- ✅ Per-request cost limits
- ✅ Daily cost caps per user
- ✅ Monthly budget tracking
- ✅ Pre-request cost estimation
- ✅ Real-time cost tracking with DoubleAdder (thread-safe)
- ✅ Automatic alerts at 80% threshold

**Key Code**:
```java
// Cost validation before execution
if (!costTracker.canProceed(userId, estimatedCost)) {
    throw new RuntimeException("Cost limit exceeded");
}

// Post-execution cost recording
costTracker.recordCost(userId, actualCost);
```

---

### 3. 🛡️ Policy Enforcement

**Location**: `src/main/java/com/travelagent/governance/PolicyEnforcer.java`

**Demo Steps**:
1. Try submitting request with:
   - Excessive tokens (>4000)
   - Non-whitelisted model
   - Blocked content
2. Show validation failure

**Enforced Policies**:

#### Model Whitelist
```yaml
allowed-models:
  - gpt-4
  - gpt-3.5-turbo
  - claude-3-sonnet
```

#### Token Limits
```yaml
max-tokens: 4000
```

#### Content Filtering
```yaml
blocked-content-categories:
  - harmful
  - illegal
  - pii
require-content-filtering: true
```

**Key Code**:
```java
PolicyValidationResult result = policyEnforcer.validate(request);
if (!result.isValid()) {
    throw new RuntimeException("Policy violation: " + result.violations());
}
```

**Applied Policies Shown**:
```
[model-whitelist, token-limit, content-filtering]
```

---

### 4. 📊 Tracing Dashboard

**Location**: `src/main/java/com/travelagent/governance/TracingService.java`

**API Endpoints**:

#### Get Recent Traces
```bash
GET http://localhost:8080/api/governance/traces?limit=20
```

#### Get Specific Trace
```bash
GET http://localhost:8080/api/governance/traces/{traceId}
```

**Trace Data Example**:
```json
{
  "traceId": "601b14c6-5b5c-4ab7-a496-f9002651eaa1",
  "startTime": "2026-05-19T15:22:33.044",
  "endTime": "2026-05-19T15:22:40.252",
  "success": true,
  "durationMs": 7208,
  "spans": [
    {
      "spanName": "OrchestratorAgent-start",
      "timestamp": "2026-05-19T15:22:33.044",
      "attributes": {
        "agent": "OrchestratorAgent",
        "model": "gpt-4",
        "policies": "[model-whitelist, token-limit]"
      }
    },
    {
      "spanName": "FlightAgent-start",
      "attributes": {
        "agent": "FlightAgent",
        "model": "gpt-3.5-turbo"
      }
    },
    {
      "spanName": "FlightAgent-complete",
      "attributes": {
        "tokens": 345,
        "cost": 0.00345
      }
    }
  ]
}
```

**Features**:
- ✅ Distributed tracing across all agents
- ✅ Request duration tracking
- ✅ Token usage per agent
- ✅ Cost attribution
- ✅ Success/failure tracking
- ✅ Policy enforcement tracking

---

### 5. 🔒 Sandbox Enforcement

**Location**: `src/main/java/com/travelagent/governance/SandboxEnforcer.java`

**Configuration** (`application.yml`):
```yaml
governance:
  sandbox:
    enabled: true
    timeout-seconds: 30
    max-memory-mb: 512
    allowed-operations:
      - read
      - compute
    blocked-operations:
      - file-write
      - network-external
      - system-call
```

**Features**:
- ✅ Isolated execution environment
- ✅ Timeout enforcement (30 seconds)
- ✅ Memory limits (512MB)
- ✅ Operation restrictions
- ✅ ThreadPoolExecutor with fixed capacity

**Key Code**:
```java
public <T> T executeInSandbox(Callable<T> task, String taskName) {
    Future<T> future = executor.submit(() -> {
        log.debug("Executing {} in sandbox", taskName);
        return task.call();
    });
    
    return future.get(
        governanceConfig.getSandbox().getTimeoutSeconds(), 
        TimeUnit.SECONDS
    );
}
```

**Demo Steps**:
1. Submit long-running request
2. Show timeout enforcement after 30 seconds
3. Logs show sandbox execution:
```
DEBUG: Executing FlightAgent in sandbox
DEBUG: Sandbox execution completed for FlightAgent in 2341ms
```

---

## 📋 Complete Demo Script

### Setup (5 minutes)
```bash
# Terminal 1 - Start LiteLLM
cd travel-agent-system
source venv/bin/activate
litellm --config litellm-config.yaml --port 4000

# Terminal 2 - Start Application
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export LITELLM_BASE_URL=http://localhost:4000
export LITELLM_API_KEY=sk-1234
mvn spring-boot:run -s maven-settings.xml
```

### Demo Flow (15 minutes)

#### 1. Show Architecture (2 min)
- Explain 5 agents + orchestrator
- Show LiteLLM as central gateway
- Display architecture diagram

#### 2. Make Travel Request (3 min)
- Navigate to http://localhost:8080
- Submit: "Plan a 5-day trip to Paris in June, budget $3000"
- Watch multi-agent coordination

#### 3. Show Cost Controls (3 min)
```bash
# Check costs
curl http://localhost:8080/api/governance/costs/user123
```
- Show cost limits in application.yml
- Explain daily/monthly caps
- Show alert thresholds

#### 4. Demonstrate Policy Enforcement (3 min)
- Show allowed models list
- Explain token limits
- Show content filtering
- Check logs for policy validation

#### 5. Display Tracing Dashboard (2 min)
```bash
# Get recent traces
curl http://localhost:8080/api/governance/traces

# Get specific trace
curl http://localhost:8080/api/governance/traces/{traceId}
```
- Show span breakdown
- Display agent execution timeline
- Show token usage and costs per agent

#### 6. Show Sandbox Enforcement (2 min)
- Point out sandbox configuration
- Show timeout settings
- Explain operation restrictions
- Show logs for sandbox execution

---

## 🎓 Key Talking Points

### Governance Benefits
1. **Cost Control**: Prevents runaway costs with multi-level limits
2. **Security**: Sandbox prevents malicious code execution
3. **Compliance**: Policy enforcement ensures regulatory compliance
4. **Observability**: Full tracing for debugging and optimization
5. **Scalability**: LiteLLM enables multi-provider strategy

### Production-Ready Features
- ✅ Thread-safe cost tracking
- ✅ Reactive programming with Project Reactor
- ✅ Comprehensive error handling
- ✅ Structured logging with SLF4J
- ✅ Metrics with Micrometer/Prometheus
- ✅ Health checks and actuator endpoints
- ✅ Configuration externalization
- ✅ Lombok for clean code

### Enterprise Considerations
- **Multi-tenancy**: Per-user cost tracking
- **Rate limiting**: Through LiteLLM configuration
- **Audit trails**: Complete request tracing
- **Disaster recovery**: Stateless design enables easy scaling
- **Monitoring**: Prometheus metrics integration

---

## 📊 Metrics & Monitoring

### Available Endpoints
```
http://localhost:8080/actuator/health
http://localhost:8080/actuator/metrics
http://localhost:8080/actuator/prometheus
http://localhost:8080/api/governance/config
http://localhost:8080/api/governance/costs/{userId}
http://localhost:8080/api/governance/traces
```

### Key Metrics
- Request duration
- Token usage
- Cost per user
- Success/failure rates
- Agent performance
- Policy violations

---

## 🚀 Next Steps / Extensions

1. **Add persistence**: Store traces in database
2. **Real-time dashboard**: WebSocket updates for monitoring
3. **Advanced policies**: Content moderation, PII detection
4. **Load balancing**: Multiple LiteLLM instances
5. **A/B testing**: Compare different models/prompts
6. **Budget alerts**: Email/Slack notifications
7. **Analytics**: Cost optimization insights

---

## 📝 Summary

This project demonstrates a **production-grade multi-agent system** with:

✅ **5 specialized AI agents** coordinated by an orchestrator  
✅ **LiteLLM gateway** for unified LLM access  
✅ **Comprehensive cost controls** (request/daily/monthly limits)  
✅ **Policy enforcement** (model whitelist, token limits, content filtering)  
✅ **Distributed tracing** with detailed span tracking  
✅ **Sandbox enforcement** (timeout, memory, operation restrictions)  
✅ **Production-ready** (reactive, thread-safe, monitored)

**Technology Stack**:
- Spring Boot 3.2.5
- Project Reactor (reactive)
- LiteLLM proxy
- Java 17
- Micrometer/Prometheus
- OpenTelemetry

**Use Cases**:
- Enterprise AI applications requiring governance
- Multi-agent systems with cost control
- LLM applications needing observability
- Regulated industries requiring audit trails
- Organizations with multiple LLM providers
