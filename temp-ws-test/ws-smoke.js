const WebSocket = require('ws');

const WS_BASE = 'ws://localhost:5679/chat?userId=';
const timeoutMs = 10000;

function connect(id) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(WS_BASE + id);
    const t = setTimeout(() => {
      reject(new Error('connect timeout for ' + id));
    }, 5000);
    ws.on('open', () => {
      clearTimeout(t);
      console.log('open', id);
      resolve(ws);
    });
    ws.on('error', (err) => {
      clearTimeout(t);
      reject(err);
    });
  });
}

(async () => {
  let a, b;
  try {
    a = await connect('100');
    b = await connect('200');
  } catch (e) {
    console.error('connect failed', e && e.message);
    process.exit(2);
  }

  const payload = 'smoke-' + Date.now();
  let received = false;
  const timer = setTimeout(() => {
    if (!received) {
      console.error('timeout: receiver did not get message');
      a.close();
      b.close();
      process.exit(3);
    }
  }, timeoutMs);

  b.on('message', (msg) => {
    console.log('B got:', msg.toString());
    if (msg.toString().includes(payload)) {
      received = true;
      clearTimeout(timer);
      console.log('SUCCESS: message delivered');
      a.close();
      b.close();
      process.exit(0);
    }
  });

  // wait a touch then send
  setTimeout(() => {
    const msg = JSON.stringify({ receiver: '200', content: payload, messageType: 'PRIVATE' });
    console.log('A sending:', msg);
    a.send(msg);
  }, 250);

})();