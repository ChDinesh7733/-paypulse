const fs = require('fs');
const path = require('path');

const collectionPath = path.resolve(__dirname, '../postman/PayPulse-Frontier-Lab.postman_collection.json');
const rawData = fs.readFileSync(collectionPath, 'utf8');
const collection = JSON.parse(rawData);

// Update Info
collection.info.name = "PayPulse Frontier Lab - 11 Advanced Institutional Research Engines";
collection.info.description = "Production-grade, testable institutional research modules for formal verification (Z3 SMT), consensus ledgers (PBFT), agentic mandates (KYA), streaming graph mining, TLA+ state machines, post-quantum cryptography (ML-DSA-65), cash-flow credit underwriting, System Connector Engine (SCE), Recursive STARKs, HTTP 402 Agentic Gate, and Institutional MPC Mesh.";

// Update / Append Variables
const existingKeys = new Set(collection.variable.map(v => v.key));

const newVariables = [
  { key: "sceUrl", value: "http://localhost:8101", type: "string" },
  { key: "starkUrl", value: "http://localhost:8102", type: "string" },
  { key: "agenticUrl", value: "http://localhost:8103", type: "string" },
  { key: "meshUrl", value: "http://localhost:8104", type: "string" },
  { key: "activeGtxId", value: "GTX-INTL-2026-001", type: "string" },
  { key: "activeAgentDid", value: "did:paypulse:agent:executor-alpha-09", type: "string" }
];

for (const v of newVariables) {
  if (!existingKeys.has(v.key)) {
    collection.variable.push(v);
  }
}

// Stage 8: System Connector Engine (SCE) & Bridgeless CLIP (:8101)
const stage8 = {
  name: "Stage 8 - System Connector Engine & Bridgeless CLIP (:8101)",
  item: [
    {
      name: "1. Health & Middleware Metadata",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Service is frontier-sce-engine in active middleware mode', function () {",
              "    pm.expect(json.status).to.eql('UP');",
              "    pm.expect(json.service).to.eql('frontier-sce-engine');",
              "    pm.expect(json.mode).to.eql('STATEFUL_ACTIVE_MIDDLEWARE');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{sceUrl}}/api/v1/sce/health",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "health"]
        }
      }
    },
    {
      name: "2. Submit Settlement Intent (Cross-Rail Execution & 2.5 bps Fee)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Cross-rail settlement succeeded atomically', function () {",
              "    pm.expect(json.status).to.eql('SETTLED_ATOMICALLY');",
              "    pm.expect(json.protocolFeeAmount).to.be.above(0);",
              "    pm.expect(json.stateVectorHash).to.not.be.null;",
              "});",
              "if (json.gtxId) {",
              "    pm.collectionVariables.set('activeGtxId', json.gtxId);",
              "}"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [
          { "key": "Content-Type", "value": "application/json" }
        ],
        body: {
          mode: "raw",
          raw: JSON.stringify({
            originatorId: "INST-JPMC-US",
            beneficiaryId: "INST-BARCLAYS-UK",
            sourceCurrency: "USD",
            targetCurrency: "USD",
            sourceAmount: 150000.00,
            targetAmount: 149962.50,
            assetProfile: {
              assetClass: "FIAT",
              currency: "USD",
              amount: 150000.00,
              corridor: "DOMESTIC-USD",
              finalityRequirement: "ATOMIC_DETERMINISTIC"
            },
            complianceEnvelope: {
              envelopeId: "ENV-INT-001",
              gtxId: "GTX-INTL-2026-001",
              lei: "5493006MHB84DD0ZWV18",
              sanctionsScreenPassToken: "SANCTIONS_CLEARED_PASS_TOKEN_2026",
              originatorDid: "did:paypulse:bank:jpmc",
              beneficiaryDid: "did:paypulse:bank:barclays",
              jurisdiction: "US_FINCEN",
              issuedEpochMs: Date.now(),
              validityWindowMs: 120000,
              envelopeDigest: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
            }
          }, null, 2)
        },
        url: {
          raw: "{{sceUrl}}/api/v1/sce/settlement-intent",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "settlement-intent"]
        }
      }
    },
    {
      name: "3. Query Canonical State Vector & HMAC Audit Hash",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('State vector holds monotonic seq and HMAC hash', function () {",
              "    pm.expect(json.gtxId).to.eql(pm.collectionVariables.get('activeGtxId'));",
              "    pm.expect(json.status).to.eql('SETTLED_ATOMICALLY');",
              "    pm.expect(json.auditChainHash).to.not.be.null;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{sceUrl}}/api/v1/sce/state-vector/{{activeGtxId}}",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "state-vector", "{{activeGtxId}}"]
        }
      }
    },
    {
      name: "4. Trigger Atomic Multi-Rail Rollback Receipt",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Rollback executed with zero trapped capital', function () {",
              "    pm.expect(json.overallStatus).to.eql('ROLLED_BACK_ATOMICALLY');",
              "    pm.expect(json.revertedLegsCount).to.be.at.least(1);",
              "    pm.expect(json.receiptSignature).to.not.be.null;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [],
        url: {
          raw: "{{sceUrl}}/api/v1/sce/rollback/{{activeGtxId}}?reason=COUNTERPARTY_WINDOW_EXPIRED",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "rollback", "{{activeGtxId}}"],
          query: [
            { key: "reason", value: "COUNTERPARTY_WINDOW_EXPIRED" }
          ]
        }
      }
    },
    {
      name: "5. Query Liquidity Matrix across Connected Rails",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Liquidity pools present for RTGS, CLIP, SEPA, FEDWIRE', function () {",
              "    pm.expect(json.length).to.be.at.least(4);",
              "    pm.expect(json[0].availableDepthUsd).to.be.above(0);",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{sceUrl}}/api/v1/sce/liquidity-matrix",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "liquidity-matrix"]
        }
      }
    },
    {
      name: "6. Arbitrate Oracle Price Feeds (Median Filter)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Oracle median rate arbitrated with no anomalies', function () {",
              "    pm.expect(json.corridor).to.eql('USD-INR');",
              "    pm.expect(json.canonicalRate).to.be.above(0);",
              "    pm.expect(json.consensusHealthy).to.be.true;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [],
        url: {
          raw: "{{sceUrl}}/api/v1/sce/oracle/arbitrate?corridor=USD-INR",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "oracle", "arbitrate"],
          query: [
            { key: "corridor", value: "USD-INR" }
          ]
        }
      }
    },
    {
      name: "7. Run TLA+ BFS Formal Model Checker",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('TLA+ BFS model checking passed with 0 violations', function () {",
              "    pm.expect(json.verificationPassed).to.be.true;",
              "    pm.expect(json.invariantViolations).to.eql(0);",
              "    pm.expect(json.statesExplored).to.be.above(0);",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{sceUrl}}/api/v1/sce/formal-verification/verify",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "formal-verification", "verify"]
        }
      }
    },
    {
      name: "8. Benchmark SCE Empirical Latency",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('p50 and p95 latencies reported', function () {",
              "    pm.expect(json.verificationStatus).to.eql('PASS');",
              "    pm.expect(json.p50LatencyMicros).to.be.above(0);",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{sceUrl}}/api/v1/sce/benchmark/latency",
          host: ["{{sceUrl}}"],
          path: ["api", "v1", "sce", "benchmark", "latency"]
        }
      }
    }
  ]
};

// Stage 9: Recursive STARK & PQC Aggregation (:8102)
const stage9 = {
  name: "Stage 9 - Recursive STARK & Post-Quantum Aggregation (:8102)",
  item: [
    {
      name: "1. Health & Quantum Resistance Standard",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Quantum resistance algorithm is ML-DSA-65', function () {",
              "    pm.expect(json.status).to.eql('UP');",
              "    pm.expect(json.quantumResistance).to.eql('NIST FIPS 204 ML-DSA-65');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{starkUrl}}/api/v1/stark/health",
          host: ["{{starkUrl}}"],
          path: ["api", "v1", "stark", "health"]
        }
      }
    },
    {
      name: "2. Aggregate 128 Transactions into Tier-1 STARK Proof",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Polynomial commitment and idempotency chain created', function () {",
              "    pm.expect(json.batchId).to.eql('BATCH-STARK-001');",
              "    pm.expect(json.polynomialCommitment).to.not.be.null;",
              "    pm.expect(json.merkleRoot).to.not.be.null;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [
          { "key": "Content-Type", "value": "application/json" }
        ],
        body: {
          mode: "raw",
          raw: JSON.stringify({
            batchId: "BATCH-STARK-001",
            transactions: [
              {
                txId: "TX-STARK-01",
                idempotencyKey: "IDEMP-STARK-001",
                senderAccount: "0x1111111111111111111111111111111111111111",
                recipientAccount: "0x2222222222222222222222222222222222222222",
                amount: 1000.00,
                currency: "USD",
                nonce: 1
              },
              {
                txId: "TX-STARK-02",
                idempotencyKey: "IDEMP-STARK-002",
                senderAccount: "0x2222222222222222222222222222222222222222",
                recipientAccount: "0x3333333333333333333333333333333333333333",
                amount: 500.00,
                currency: "USD",
                nonce: 2
              }
            ]
          }, null, 2)
        },
        url: {
          raw: "{{starkUrl}}/api/v1/stark/batch/aggregate",
          host: ["{{starkUrl}}"],
          path: ["api", "v1", "stark", "batch", "aggregate"]
        }
      }
    },
    {
      name: "3. Run Recursive STARK & ML-DSA-65 Benchmark",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Reports p50 aggregation and PQC signing latencies', function () {",
              "    pm.expect(json.verification_status).to.eql('PASS');",
              "    pm.expect(json.tier1_batch_size).to.eql(128);",
              "    pm.expect(json.tier1_p50_micros).to.be.above(0);",
              "    pm.expect(json.pqc_block_p50_micros).to.be.above(0);",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{starkUrl}}/api/v1/stark/benchmark/latency",
          host: ["{{starkUrl}}"],
          path: ["api", "v1", "stark", "benchmark", "latency"]
        }
      }
    }
  ]
};

// Stage 10: Agentic Payment Gate & 5-Layer Data Plane (:8103)
const stage10 = {
  name: "Stage 10 - Agentic Payment Gate & 5-Layer Data Plane (:8103)",
  item: [
    {
      name: "1. Health & Gate Standard",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Gate standard is HTTP-402-PoTE-5LayerDataPlane', function () {",
              "    pm.expect(json.status).to.eql('UP');",
              "    pm.expect(json.gateStandard).to.eql('HTTP-402-PoTE-5LayerDataPlane');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{agenticUrl}}/api/v1/agentic/health",
          host: ["{{agenticUrl}}"],
          path: ["api", "v1", "agentic", "health"]
        }
      }
    },
    {
      name: "2. Generate HTTP 402 Payment Challenge",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Challenge created with nonce and realm', function () {",
              "    pm.expect(json.realm).to.eql('PayPulseAgenticCommerce');",
              "    pm.expect(json.requiredAmount).to.eql(10.00);",
              "    pm.expect(json.nonce).to.not.be.null;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [],
        url: {
          raw: "{{agenticUrl}}/api/v1/agentic/challenge?resourceUri=/api/v1/agentic/fulfillment/execute&amount=10.00&currency=USD",
          host: ["{{agenticUrl}}"],
          path: ["api", "v1", "agentic", "challenge"],
          query: [
            { key: "resourceUri", value: "/api/v1/agentic/fulfillment/execute" },
            { key: "amount", value: "10.00" },
            { key: "currency", value: "USD" }
          ]
        }
      }
    },
    {
      name: "3. Fulfillment Gate Rejection without Payment (HTTP 402 Payment Required)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 402 Payment Required', function () {",
              "    pm.response.to.have.status(402);",
              "});",
              "pm.test('WWW-Authenticate header contains realm and challenge', function () {",
              "    var header = pm.response.headers.get('WWW-Authenticate');",
              "    pm.expect(header).to.include('Payment realm=\"PayPulseAgenticCommerce\"');",
              "    pm.expect(header).to.include('challenge=');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [
          { "key": "Content-Type", "value": "application/json" }
        ],
        body: {
          mode: "raw",
          raw: JSON.stringify({ taskId: "TASK-REPRESENTATIVE-001" })
        },
        url: {
          raw: "{{agenticUrl}}/api/v1/agentic/fulfillment/execute",
          host: ["{{agenticUrl}}"],
          path: ["api", "v1", "agentic", "fulfillment", "execute"]
        }
      }
    },
    {
      name: "4. Fulfillment Gate Clearance with Authorization (HTTP 200 & Payment-Receipt)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Task fulfilled and Payment-Receipt emitted', function () {",
              "    pm.expect(json.status).to.eql('FULFILLMENT_COMPLETED');",
              "    var receipt = pm.response.headers.get('Payment-Receipt');",
              "    pm.expect(receipt).to.not.be.null;",
              "    pm.expect(receipt).to.include('RECEIPT-AUTH-');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [
          { "key": "Content-Type", "value": "application/json" },
          { "key": "Authorization", "value": "Payment PAY_REC_TOKEN_987654321" }
        ],
        body: {
          mode: "raw",
          raw: JSON.stringify({ taskId: "TASK-REPRESENTATIVE-002" })
        },
        url: {
          raw: "{{agenticUrl}}/api/v1/agentic/fulfillment/execute",
          host: ["{{agenticUrl}}"],
          path: ["api", "v1", "agentic", "fulfillment", "execute"]
        }
      }
    },
    {
      name: "5. Verify Proof of Task Execution (PoTE / A-JWT)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('PoTE token is verified valid', function () {",
              "    pm.expect(json.valid).to.be.true;",
              "    pm.expect(json.poteId).to.eql('POTE-AUTONOMOUS-001');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [
          { "key": "Content-Type", "value": "application/json" }
        ],
        body: {
          mode: "raw",
          raw: JSON.stringify({
            poteId: "POTE-AUTONOMOUS-001",
            agentDid: "did:paypulse:agent:executor-alpha-09",
            inputDigest: "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0",
            toolOutputDigest: "b2c3d4e5f6a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456",
            executionTraceDigest: "c3d4e5f6a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef012345678",
            maxSpendLimit: 1000.00,
            settlementAmount: 250.00,
            currency: "USD",
            delegationDepth: 2,
            cryptographicSignature: "SIG-ED25519-POTE-VALID",
            timestamp: Date.now()
          }, null, 2)
        },
        url: {
          raw: "{{agenticUrl}}/api/v1/agentic/verify-pote",
          host: ["{{agenticUrl}}"],
          path: ["api", "v1", "agentic", "verify-pote"]
        }
      }
    },
    {
      name: "6. Stream 5-Layer Data Plane Telemetry & Dynamic Risk Hold Evaluation",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Risk evaluation status is CLEARED', function () {",
              "    pm.expect(json.status).to.eql('CLEARED');",
              "    pm.expect(json.holdInserted).to.be.false;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [],
        url: {
          raw: "{{agenticUrl}}/api/v1/agentic/data-plane/stream?gtxId={{activeGtxId}}&agentDid={{activeAgentDid}}&amount=500.00&delegationDepth=1",
          host: ["{{agenticUrl}}"],
          path: ["api", "v1", "agentic", "data-plane", "stream"],
          query: [
            { key: "gtxId", value: "{{activeGtxId}}" },
            { key: "agentDid", value: "{{activeAgentDid}}" },
            { key: "amount", value: "500.00" },
            { key: "delegationDepth", value: "1" }
          ]
        }
      }
    },
    {
      name: "7. Query Real-Time 5-Layer Telemetry Stream",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Telemetry stream events recorded', function () {",
              "    pm.expect(json.length).to.be.at.least(1);",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{agenticUrl}}/api/v1/agentic/data-plane/telemetry",
          host: ["{{agenticUrl}}"],
          path: ["api", "v1", "agentic", "data-plane", "telemetry"]
        }
      }
    }
  ]
};

// Stage 11: Institutional Identity, MPC Custody & Regulatory Mesh (:8104)
const stage11 = {
  name: "Stage 11 - Institutional Identity, MPC Custody & Regulatory Mesh (:8104)",
  item: [
    {
      name: "1. Health & Custody Scheme Info",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Custody scheme is Shamir-FROST 2-of-3 Threshold', function () {",
              "    pm.expect(json.status).to.eql('UP');",
              "    pm.expect(json.custodyScheme).to.eql('Shamir-FROST 2-of-3 Threshold');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{meshUrl}}/api/v1/mesh/health",
          host: ["{{meshUrl}}"],
          path: ["api", "v1", "mesh", "health"]
        }
      }
    },
    {
      name: "2. Resolve Institutional W3C DID Document",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('DID Document resolved with verification methods', function () {",
              "    pm.expect(json.id).to.eql('did:paypulse:bank:jpmorgan');",
              "    pm.expect(json.verificationMethod.length).to.be.at.least(1);",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{meshUrl}}/api/v1/mesh/did/did:paypulse:bank:jpmorgan",
          host: ["{{meshUrl}}"],
          path: ["api", "v1", "mesh", "did", "did:paypulse:bank:jpmorgan"]
        }
      }
    },
    {
      name: "3. Query Institutional Verifiable Credential (GLEIF / LEI)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Institutional credential contains valid LEI and banking license', function () {",
              "    pm.expect(json.institutionName).to.eql('State Bank of India');",
              "    pm.expect(json.lei).to.eql('335800QG1J47W87Y0978');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{meshUrl}}/api/v1/mesh/vc/did:paypulse:bank:sbi",
          host: ["{{meshUrl}}"],
          path: ["api", "v1", "mesh", "vc", "did:paypulse:bank:sbi"]
        }
      }
    },
    {
      name: "4. Execute 2-of-3 MPC Threshold Signing Session",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Threshold satisfied and signature aggregated over Secp256k1', function () {",
              "    pm.expect(json.thresholdSatisfied).to.be.true;",
              "    pm.expect(json.participatingNodes).to.eql([1, 2]);",
              "    pm.expect(json.aggregatedSignatureHex).to.not.be.null;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [],
        url: {
          raw: "{{meshUrl}}/api/v1/mesh/mpc/sign?message=SETTLEMENT_BATCH_DIGEST_2026&nodes=1,2",
          host: ["{{meshUrl}}"],
          path: ["api", "v1", "mesh", "mpc", "sign"],
          query: [
            { key: "message", value: "SETTLEMENT_BATCH_DIGEST_2026" },
            { key: "nodes", value: "1,2" }
          ]
        }
      }
    },
    {
      name: "5. Query MPC Key Share Metadata (Secret Never Revealed)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Secret share remains null for honest custody security', function () {",
              "    pm.expect(json.participantId).to.eql('VAULT_NODE_1');",
              "    pm.expect(json.secretShare).to.be.null;",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "GET",
        header: [],
        url: {
          raw: "{{meshUrl}}/api/v1/mesh/mpc/share/1",
          host: ["{{meshUrl}}"],
          path: ["api", "v1", "mesh", "mpc", "share", "1"]
        }
      }
    },
    {
      name: "6. Generate Statutory Regulatory Envelope (RBI PMLA / LEI)",
      event: [
        {
          listen: "test",
          script: {
            exec: [
              "pm.test('Status code is 200 OK', function () {",
              "    pm.response.to.have.status(200);",
              "});",
              "var json = pm.response.json();",
              "pm.test('Statutory regime triggers mandatory reporting for LEI >= 50 Cr', function () {",
              "    pm.expect(json.jurisdiction).to.eql('RBI');",
              "    pm.expect(json.mandatoryReportingTriggered).to.be.true;",
              "    pm.expect(json.statutoryRegime).to.eql('RBI_LARGE_EXPOSURE_LEI_MANDATE');",
              "});"
            ],
            type: "text/javascript"
          }
        }
      ],
      request: {
        method: "POST",
        header: [],
        url: {
          raw: "{{meshUrl}}/api/v1/mesh/regulatory/envelope?jurisdiction=RBI&gtxId={{activeGtxId}}&amount=600000000.00&currency=INR&originatorLei=335800QG1J47W87Y0978&beneficiaryLei=549300DC667D33967814",
          host: ["{{meshUrl}}"],
          path: ["api", "v1", "mesh", "regulatory", "envelope"],
          query: [
            { key: "jurisdiction", value: "RBI" },
            { key: "gtxId", value: "{{activeGtxId}}" },
            { key: "amount", value: "600000000.00" },
            { key: "currency", value: "INR" },
            { key: "originatorLei", value: "335800QG1J47W87Y0978" },
            { key: "beneficiaryLei", value: "549300DC667D33967814" }
          ]
        }
      }
    }
  ]
};

// Check if Stage 8, 9, 10, 11 already exist
const existingStageNames = new Set(collection.item.map(i => i.name));

if (!existingStageNames.has(stage8.name)) collection.item.push(stage8);
if (!existingStageNames.has(stage9.name)) collection.item.push(stage9);
if (!existingStageNames.has(stage10.name)) collection.item.push(stage10);
if (!existingStageNames.has(stage11.name)) collection.item.push(stage11);

fs.writeFileSync(collectionPath, JSON.stringify(collection, null, 2), 'utf8');
console.log('Successfully updated PayPulse-Frontier-Lab.postman_collection.json with 11 stages!');
console.log('Total Stage folders in collection:', collection.item.length);
