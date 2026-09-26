import http from 'http';

const TARGET_URL = 'http://localhost:8085/events/batch';
const TOTAL_REQUESTS = 500;
const BATCH_SIZE = 10; // 10 events per batch = 5,000 events total
const CONCURRENCY = 20;

function createBatch(batchId, reqId) {
  const events = [];
  for (let i = 0; i < BATCH_SIZE; i++) {
    events.push({
      eventId: `BENCH-${batchId}-${reqId}-${i}`,
      eventTime: new Date().toISOString(),
      machineId: `MCH-${(i % 5) + 1}`,
      factoryId: "FAC-BENCH",
      lineId: "LINE-1",
      durationMs: 1000 + i * 10,
      defectCount: i % 3 === 0 ? 1 : 0
    });
  }
  return JSON.stringify(events);
}

function sendRequest(batchId, reqId) {
  return new Promise((resolve) => {
    const payload = createBatch(batchId, reqId);
    const start = process.hrtime.bigint();

    const req = http.request(TARGET_URL, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Content-Length': Buffer.byteLength(payload)
      }
    }, (res) => {
      let body = '';
      res.on('data', (chunk) => body += chunk);
      res.on('end', () => {
        const end = process.hrtime.bigint();
        const durationMs = Number(end - start) / 1e6;
        resolve({ status: res.statusCode, durationMs });
      });
    });

    req.on('error', (err) => {
      const end = process.hrtime.bigint();
      const durationMs = Number(end - start) / 1e6;
      resolve({ status: 500, durationMs, error: err.message });
    });

    req.write(payload);
    req.end();
  });
}

async function runLoadTest() {
  console.log(`Starting Local Load Test...`);
  console.log(`Target: ${TARGET_URL}`);
  console.log(`Total Batch Requests: ${TOTAL_REQUESTS} (${TOTAL_REQUESTS * BATCH_SIZE} total events)`);
  console.log(`Concurrency Workers: ${CONCURRENCY}`);

  const results = [];
  const startTime = process.hrtime.bigint();

  let completed = 0;
  async function worker(workerId) {
    while (completed < TOTAL_REQUESTS) {
      const currentId = completed++;
      if (currentId >= TOTAL_REQUESTS) break;
      const res = await sendRequest(workerId, currentId);
      results.push(res);
    }
  }

  const workers = Array.from({ length: CONCURRENCY }, (_, i) => worker(i));
  await Promise.all(workers);

  const endTime = process.hrtime.bigint();
  const totalSeconds = Number(endTime - startTime) / 1e9;

  const latencies = results.map(r => r.durationMs).sort((a, b) => a - b);
  const successCount = results.filter(r => r.status === 200).length;
  const errorCount = results.length - successCount;

  const p50 = latencies[Math.floor(latencies.length * 0.50)].toFixed(2);
  const p95 = latencies[Math.floor(latencies.length * 0.95)].toFixed(2);
  const p99 = latencies[Math.floor(latencies.length * 0.99)].toFixed(2);
  const throughput = (results.length / totalSeconds).toFixed(2);
  const eventThroughput = ((results.length * BATCH_SIZE) / totalSeconds).toFixed(2);
  const errorRate = ((errorCount / results.length) * 100).toFixed(2);

  const summary = `
================ LOCAL LOAD TEST BENCHMARK RESULTS ================
Execution Host: Local Laptop (Windows 11 x64, Intel/AMD Multi-core, 16GB RAM)
JVM Environment: OpenJDK 17.0.17 (Eclipse Adoptium)
Target Endpoint: http://localhost:8085/events/batch
Total Batches Sent: ${results.length} (${results.length * BATCH_SIZE} Total Machine Events)
Concurrent Workers: ${CONCURRENCY}
Total Time Elapsed: ${totalSeconds.toFixed(2)} seconds

---------------- PERFORMANCE METRICS ----------------
Batch Throughput:      ${throughput} req/sec
Event Ingestion Rate:  ${eventThroughput} events/sec
p50 Latency:           ${p50} ms
p95 Latency:           ${p95} ms
p99 Latency:           ${p99} ms
Error Rate:            ${errorRate}% (${errorCount} errors / ${results.length} requests)
===================================================================
`;

  console.log(summary);
  return summary;
}

runLoadTest().catch(console.error);