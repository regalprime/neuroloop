// Giải mã base64 → Uint8Array (runtime Vela không có atob).
const ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/'
const LOOKUP = new Uint8Array(256)
for (let i = 0; i < ALPHABET.length; i++) LOOKUP[ALPHABET.charCodeAt(i)] = i

function decode(b64) {
  let len = b64.length
  while (len > 0 && b64.charAt(len - 1) === '=') len--
  const out = new Uint8Array(Math.floor((len * 3) / 4))
  let o = 0
  let i = 0
  while (i + 4 <= len) {
    const n =
      (LOOKUP[b64.charCodeAt(i)] << 18) |
      (LOOKUP[b64.charCodeAt(i + 1)] << 12) |
      (LOOKUP[b64.charCodeAt(i + 2)] << 6) |
      LOOKUP[b64.charCodeAt(i + 3)]
    out[o++] = (n >> 16) & 0xff
    out[o++] = (n >> 8) & 0xff
    out[o++] = n & 0xff
    i += 4
  }
  const rest = len - i
  if (rest === 2) {
    const n = (LOOKUP[b64.charCodeAt(i)] << 18) | (LOOKUP[b64.charCodeAt(i + 1)] << 12)
    out[o++] = (n >> 16) & 0xff
  } else if (rest === 3) {
    const n =
      (LOOKUP[b64.charCodeAt(i)] << 18) |
      (LOOKUP[b64.charCodeAt(i + 1)] << 12) |
      (LOOKUP[b64.charCodeAt(i + 2)] << 6)
    out[o++] = (n >> 16) & 0xff
    out[o++] = (n >> 8) & 0xff
  }
  return out
}

module.exports = { decode }
