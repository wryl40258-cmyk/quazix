// libsodium's crypto_box_seal in plain Node: GitHub only accepts secrets encrypted this way.
import crypto from 'node:crypto';

const u64 = (1n << 64n) - 1n;
const rotr = (x, n) => ((x >> BigInt(n)) | (x << BigInt(64 - n))) & u64;
const IV = [0x6a09e667f3bcc908n, 0xbb67ae8584caa73bn, 0x3c6ef372fe94f82bn, 0xa54ff53a5f1d36f1n, 0x510e527fade682d1n, 0x9b05688c2b3e6c1fn, 0x1f83d9abfb41bd6bn, 0x5be0cd19137e2179n];
const SIGMA = ['0123456789abcdef', 'ea489fd61c02b753', 'b8c052fdae367194', '7931dcbe265a40f8', '905724afe1bc683d', '2c6a0b834d75fe19', 'c51fed4a0763928b', 'db7ec13950f4862a', '6fe9b308c2d714a5', 'a2847615fb9e3cd0']
  .map((r) => [...r].map((c) => parseInt(c, 16)));

export function blake2b(data, outLen) { // one block is all we ever need (64 bytes in)
  if (data.length > 128) throw new Error('input too long');
  const block = Buffer.alloc(128); Buffer.from(data).copy(block);
  const m = Array.from({ length: 16 }, (_, i) => block.readBigUInt64LE(i * 8));
  const h = [...IV]; h[0] ^= 0x01010000n ^ BigInt(outLen);
  const v = [...h, ...IV]; v[12] ^= BigInt(data.length); v[14] ^= u64;
  const g = (a, b, c, d, x, y) => {
    v[a] = (v[a] + v[b] + x) & u64; v[d] = rotr(v[d] ^ v[a], 32); v[c] = (v[c] + v[d]) & u64; v[b] = rotr(v[b] ^ v[c], 24);
    v[a] = (v[a] + v[b] + y) & u64; v[d] = rotr(v[d] ^ v[a], 16); v[c] = (v[c] + v[d]) & u64; v[b] = rotr(v[b] ^ v[c], 63);
  };
  for (let r = 0; r < 12; r++) {
    const s = SIGMA[r % 10];
    g(0, 4, 8, 12, m[s[0]], m[s[1]]); g(1, 5, 9, 13, m[s[2]], m[s[3]]); g(2, 6, 10, 14, m[s[4]], m[s[5]]); g(3, 7, 11, 15, m[s[6]], m[s[7]]);
    g(0, 5, 10, 15, m[s[8]], m[s[9]]); g(1, 6, 11, 12, m[s[10]], m[s[11]]); g(2, 7, 8, 13, m[s[12]], m[s[13]]); g(3, 4, 9, 14, m[s[14]], m[s[15]]);
  }
  const out = Buffer.alloc(64);
  for (let i = 0; i < 8; i++) out.writeBigUInt64LE(h[i] ^ v[i] ^ v[i + 8], i * 8);
  return out.subarray(0, outLen);
}

const CONST = [0x61707865, 0x3320646e, 0x79622d32, 0x6b206574];
function salsa(key, input, hashed) {
  const k = Array.from({ length: 8 }, (_, i) => key.readUInt32LE(i * 4)), n = Array.from({ length: 4 }, (_, i) => input.readUInt32LE(i * 4));
  const s = [CONST[0], k[0], k[1], k[2], k[3], CONST[1], n[0], n[1], n[2], n[3], CONST[2], k[4], k[5], k[6], k[7], CONST[3]], x = [...s];
  const q = (a, b, c, d) => {
    const R = (y, z) => (y << z) | (y >>> (32 - z));
    x[b] ^= R((x[a] + x[d]) | 0, 7); x[c] ^= R((x[b] + x[a]) | 0, 9); x[d] ^= R((x[c] + x[b]) | 0, 13); x[a] ^= R((x[d] + x[c]) | 0, 18);
  };
  for (let i = 0; i < 10; i++) {
    q(0, 4, 8, 12); q(5, 9, 13, 1); q(10, 14, 2, 6); q(15, 3, 7, 11);
    q(0, 1, 2, 3); q(5, 6, 7, 4); q(10, 11, 8, 9); q(15, 12, 13, 14);
  }
  const words = hashed ? [0, 5, 10, 15, 6, 7, 8, 9].map((i) => x[i]) : x.map((y, i) => (y + s[i]) | 0);
  const out = Buffer.alloc(words.length * 4); words.forEach((w, i) => out.writeInt32LE(w | 0, i * 4));
  return out;
}

function poly1305(key, msg) {
  const le = (b) => BigInt('0x' + (Buffer.from(b).reverse().toString('hex') || '0'));
  const p = (1n << 130n) - 5n, r = le(key.subarray(0, 16)) & 0x0ffffffc0ffffffc0ffffffc0fffffffn;
  let a = 0n;
  for (let i = 0; i < msg.length; i += 16) a = ((a + le(Buffer.concat([msg.subarray(i, i + 16), Buffer.from([1])]))) * r) % p;
  a = (a + le(key.subarray(16, 32))) & ((1n << 128n) - 1n);
  return Buffer.from(a.toString(16).padStart(32, '0'), 'hex').reverse();
}

const spki = (raw) => crypto.createPublicKey({ key: Buffer.concat([Buffer.from('302a300506032b656e032100', 'hex'), raw]), format: 'der', type: 'spki' });

export function seal(message, publicKey) {
  const { publicKey: epk, privateKey: esk } = crypto.generateKeyPairSync('x25519');
  const pub = epk.export({ format: 'der', type: 'spki' }).subarray(-32), msg = Buffer.from(message);
  const nonce = blake2b(Buffer.concat([pub, publicKey]), 24);
  const shared = salsa(crypto.diffieHellman({ privateKey: esk, publicKey: spki(publicKey) }), Buffer.alloc(16), true);
  const sub = salsa(shared, nonce.subarray(0, 16), true);
  const stream = Buffer.alloc(32 + msg.length);
  for (let i = 0; i * 64 < stream.length; i++) {
    const ctr = Buffer.alloc(16); nonce.copy(ctr, 0, 16, 24); ctr.writeUInt32LE(i, 8);
    salsa(sub, ctr, false).copy(stream, i * 64);
  }
  const box = Buffer.alloc(msg.length);
  for (let i = 0; i < msg.length; i++) box[i] = msg[i] ^ stream[32 + i];
  return Buffer.concat([pub, poly1305(stream.subarray(0, 32), box), box]);
}
