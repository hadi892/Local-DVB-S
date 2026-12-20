/**
 * Local-DVB-S Android companion server.
 *
 * Intended to run inside the Android app's embedded Node.js runtime.
 * Binds only to loopback; it is not exposed to the LAN or public internet.
 *
 * This is a control/status API only. It does NOT tune satellite RF, decode
 * DVB-S/S2, accept SRT, or transcode media. Those functions need a verified
 * live MPEG-TS source and a compatible media pipeline.
 */
'use strict';

const http = require('http');
const HOST = '127.0.0.1';
const PORT = 5000;

const server = http.createServer((req, res) => {
  const url = new URL(req.url || '/', `http://${HOST}:${PORT}`);
  res.setHeader('Access-Control-Allow-Origin', 'http://127.0.0.1:5000');
  res.setHeader('Access-Control-Allow-Methods', 'GET, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
  res.setHeader('Cache-Control', 'no-store');

  if (req.method === 'OPTIONS') {
    res.writeHead(204).end();
    return;
  }

  if (req.method !== 'GET') {
    res.writeHead(405, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ error: 'method_not_allowed' }));
    return;
  }

  if (url.pathname === '/health' || url.pathname === '/api/status') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({
      service: 'Local-DVB-S',
      status: 'ready',
      bind: HOST,
      port: PORT,
      mode: 'local-control-api',
      liveInputConnected: false,
      transcoding: false,
      targetBitrateKbps: 24,
      note: 'No live MPEG-TS source or transcoder is connected yet.'
    }));
    return;
  }

  res.writeHead(404, { 'Content-Type': 'application/json; charset=utf-8' });
  res.end(JSON.stringify({ error: 'not_found' }));
});

server.listen(PORT, HOST, () => {
  console.log(`Local-DVB-S server listening on http://${HOST}:${PORT}`);
});

server.on('error', (err) => {
  console.error('Local-DVB-S server failed:', err.message);
});
