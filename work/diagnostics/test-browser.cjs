'use strict';
const assert = require('node:assert/strict');
const net = require('node:net');
const {once} = require('node:events');

async function test() {
  const probe = net.createServer().listen(0, '127.0.0.1');
  await once(probe, 'listening');
  const {port} = probe.address();
  await new Promise(resolve => probe.close(resolve));
  require('./remote.cjs')(port);
  const base = 'http://127.0.0.1:' + port;
  for (const route of ['/', '/studio', '/devices', '/remote']) {
    const response = await fetch(base + route);
    assert.equal(response.status, 200, route);
    const html = await response.text();
    assert.match(html, /id="pair"/);
    assert.equal(html.includes('id="surface"'), route !== '/remote', route);
  }
  for (const [origin, expected] of [[base, 401], ['https://example.org', 403]]) {
    const result = await fetch(base + '/studio/status', {
      method: 'POST', headers: {Origin: origin}, body: '{}'
    });
    assert.equal(result.status, expected);
  }
  console.log('PASS: browser studio, embedded view, remote and access checks');
}
test().then(() => process.exit(0), error => { console.error(error); process.exit(1); });
