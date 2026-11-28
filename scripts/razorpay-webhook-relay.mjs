import { createServer, request } from "node:http";

const backendPort = Number(process.argv[2]);
if (!Number.isInteger(backendPort) || backendPort < 1 || backendPort > 65535 || backendPort === 18765) {
  throw new Error("Pass the Spring Boot port as the first argument.");
}

const path = "/api/v1/webhooks/razorpay";
const limit = 256 * 1024;

createServer(async (incoming, outgoing) => {
  if (incoming.url !== path || incoming.method !== "POST") {
    outgoing.writeHead(404).end();
    return;
  }

  const chunks = [];
  let size = 0;
  try {
    for await (const chunk of incoming) {
      size += chunk.length;
      if (size > limit) {
        outgoing.writeHead(413, { Connection: "close" }).end();
        return;
      }
      chunks.push(chunk);
    }
  } catch {
    outgoing.writeHead(400).end();
    return;
  }

  const headers = { "content-length": size };
  for (const name of ["content-type", "x-razorpay-event-id", "x-razorpay-signature"]) {
    const value = incoming.headers[name];
    if (value !== undefined) headers[name] = value;
  }
  const upstream = request({
    hostname: "127.0.0.1", port: backendPort, path, method: "POST", headers, timeout: 4000,
  }, response => {
    outgoing.writeHead(response.statusCode ?? 502, {
      "content-type": response.headers["content-type"] ?? "application/octet-stream",
    });
    response.on("error", () => outgoing.destroy());
    response.pipe(outgoing);
  });
  upstream.on("timeout", () => upstream.destroy());
  upstream.on("error", () => {
    if (!outgoing.headersSent) outgoing.writeHead(502).end();
    else outgoing.destroy();
  });
  upstream.end(Buffer.concat(chunks, size));
}).listen(18765, "127.0.0.1", () => {
  console.log(`Forwarding POST ${path} from 127.0.0.1:18765 to 127.0.0.1:${backendPort}`);
});
