#!/usr/bin/env node
// Deterministic OpenAI/Anthropic mock used for local Android smoke tests.
// Usage: MOCK_DELAY_MS=350 node tools/mock-model-server.mjs
import http from 'node:http';

const PORT = Number(process.env.MOCK_PORT || 38081);
const DELAY_MS = Number(process.env.MOCK_DELAY_MS || 350);
const SPEAKER_RE = /完全成为「(.+?)」/;
const MEMORY_MARK = '严谨的剧本记录员';
const perSpeaker = new Map();
let requestCount = 0;

function readBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on('data', (chunk) => chunks.push(chunk));
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
    req.on('error', reject);
  });
}

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
  });
  res.end(body);
}

function speakerFrom(body) {
  const system = body.format === 'anthropic'
    ? String(body.raw.system || '')
    : String(body.raw.messages?.[0]?.content || '');
  return system.match(SPEAKER_RE)?.[1] || 'Character';
}

function assistantLine(speaker) {
  const n = (perSpeaker.get(speaker) || 0) + 1;
  perSpeaker.set(speaker, n);
  return `${speaker}：The rain taps the station glass as ${speaker} glances toward the platform (beat ${n}). "We should decide what comes next before the last train leaves."`;
}

function summaryLine() {
  return '【长期记忆】\nTwo travelers wait on a rain-soaked platform at midnight. Their conversation has begun to reveal an old promise; the station clock is running down.';
}

const server = http.createServer(async (req, res) => {
  const path = (req.url || '').split('?')[0];
  if (req.method === 'GET' && path === '/health') {
    sendJson(res, 200, { ok: true, requests: requestCount });
    return;
  }
  if (req.method === 'GET' && path === '/v1/models') {
    sendJson(res, 200, {
      object: 'list',
      data: [
        { id: 'gpt-4o-mini', object: 'model' },
        { id: 'gpt-4o', object: 'model' },
        { id: 'claude-sonnet-4-5', object: 'model' },
        { id: 'claude-opus-4-1', object: 'model' },
        { id: 'mock-model', object: 'model' },
      ],
    });
    return;
  }

  if (req.method !== 'POST' || !['/v1/chat/completions', '/v1/messages'].includes(path)) {
    sendJson(res, 404, { error: { message: 'Not found', type: 'not_found_error' } });
    return;
  }

  const rawText = await readBody(req);
  let raw;
  try {
    raw = JSON.parse(rawText);
  } catch {
    sendJson(res, 400, { error: { message: 'Invalid JSON', type: 'invalid_request_error' } });
    return;
  }
  requestCount += 1;
  const format = path === '/v1/messages' ? 'anthropic' : 'openai';
  if (format === 'openai' && !/^Bearer\s+\S+/i.test(String(req.headers.authorization || ''))) {
    sendJson(res, 401, { error: { message: 'Missing or invalid bearer token', type: 'authentication_error' } });
    return;
  }
  if (format === 'anthropic' && (!req.headers['x-api-key'] || !req.headers['anthropic-version'])) {
    sendJson(res, 401, { error: { message: 'Missing x-api-key or anthropic-version', type: 'authentication_error' } });
    return;
  }

  const model = String(raw.model || 'mock-model');
  const isMemory = format === 'anthropic'
    ? String(raw.system || '').includes(MEMORY_MARK)
    : String(raw.messages?.[0]?.content || '').includes(MEMORY_MARK);
  const body = { format, raw };
  const speaker = isMemory ? null : speakerFrom(body);
  const content = isMemory ? summaryLine() : assistantLine(speaker);
  console.log(
    `[mock ${requestCount}] ${format} ${path} model=${model} speaker=${speaker || 'memory'} ` +
      `messages=${Array.isArray(raw.messages) ? raw.messages.length : 0} ` +
      `temp=${raw.temperature ?? '-'} max_tokens=${raw.max_tokens ?? '-'}`,
  );

  await new Promise((resolve) => setTimeout(resolve, DELAY_MS));
  if (format === 'openai') {
    sendJson(res, 200, {
      id: `chatcmpl-${requestCount}`,
      object: 'chat.completion',
      model,
      choices: [
        {
          index: 0,
          message: { role: 'assistant', content },
          finish_reason: 'stop',
        },
      ],
      usage: { prompt_tokens: 180, completion_tokens: 64, total_tokens: 244 },
    });
  } else {
    sendJson(res, 200, {
      id: `msg_${requestCount}`,
      type: 'message',
      role: 'assistant',
      model,
      content: [{ type: 'text', text: content }],
      stop_reason: 'end_turn',
      usage: { input_tokens: 180, output_tokens: 64 },
    });
  }
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`Mock model server listening on http://127.0.0.1:${PORT} (delay ${DELAY_MS}ms)`);
});
