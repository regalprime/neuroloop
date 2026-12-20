#!/usr/bin/env node
/*
 * Build app NeuroLoop Map (.rpk) cho Mi Band 9.
 *
 *   npm install
 *   npm run build                                   # gói dev: com.neuroloop.neuroloop.dev
 *   npm run build -- --package com.neuroloop.neuroloop   # gói prod
 *
 * Mi Fitness chỉ cho app điện thoại và app vòng tay nói chuyện khi CÙNG tên gói và CÙNG chứng chỉ ký.
 * Script tự xuất chứng chỉ từ keystore đang ký APK (mặc định keystore debug của Android:
 * ~/.android/debug.keystore) sang sign/debug + sign/release (định dạng PEM mà aiot-toolkit cần).
 *
 * Tuỳ chọn: --keystore <path> --alias <alias> --storepass <pass> --resign (xuất lại chứng chỉ)
 */
const fs = require('fs')
const os = require('os')
const path = require('path')
const zlib = require('zlib')
const { spawnSync } = require('child_process')

const root = path.resolve(__dirname, '..')
const args = parseArgs(process.argv.slice(2))

const manifestPath = path.join(root, 'src', 'manifest.json')
const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'))
const pkg = args.package || manifest.package

// 1) Tên gói phải trùng applicationId của APK
if (manifest.package !== pkg) {
  manifest.package = pkg
  fs.writeFileSync(manifestPath, JSON.stringify(manifest, null, 2) + '\n')
}
console.log(`• Gói: ${pkg}`)

// 2) Chứng chỉ ký
const signDebug = path.join(root, 'sign', 'debug')
const signRelease = path.join(root, 'sign', 'release')
if (args.resign || !fs.existsSync(path.join(signDebug, 'private.pem'))) {
  exportSigning({
    keystore: args.keystore || path.join(os.homedir(), '.android', 'debug.keystore'),
    alias: args.alias || 'androiddebugkey',
    storepass: args.storepass || 'android',
  })
}
console.log('• Chứng chỉ ký: sign/debug, sign/release')

// 3) Icon
const logoPath = path.join(root, 'src', 'logo.png')
if (!fs.existsSync(logoPath)) {
  fs.writeFileSync(logoPath, makeLogo(192))
  console.log('• Đã tạo src/logo.png')
}

// 4) Build bằng aiot-toolkit
const bin = path.join(root, 'node_modules', 'aiot-toolkit', 'lib', 'bin.js')
if (!fs.existsSync(bin)) fail('Chưa cài aiot-toolkit — chạy "npm install" trong thư mục band-app trước.')
const build = spawnSync(process.execPath, [bin, 'build'], { cwd: root, stdio: 'inherit', shell: false })
if (build.status !== 0) fail('aiot build lỗi')

const dist = path.join(root, 'dist')
const rpks = fs.existsSync(dist) ? fs.readdirSync(dist).filter((f) => f.endsWith('.rpk')) : []
console.log('\n✓ Xong. File cài lên vòng tay:')
rpks.forEach((f) => console.log('  ' + path.join(dist, f)))

// ---------------------------------------------------------------------------

function exportSigning({ keystore, alias, storepass }) {
  if (!fs.existsSync(keystore)) fail(`Không thấy keystore: ${keystore}`)
  const keytool = findTool('keytool', process.env.JAVA_HOME && path.join(process.env.JAVA_HOME, 'bin'))
  const openssl = findTool('openssl')
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'nl-sign-'))
  const p12 = path.join(tmp, 'key.p12')
  const pem = path.join(tmp, 'private.pem')
  const cert = path.join(tmp, 'certificate.pem')
  try {
    run(keytool, [
      '-importkeystore', '-noprompt',
      '-srckeystore', keystore, '-srcstorepass', storepass, '-srcalias', alias,
      '-destkeystore', p12, '-deststoretype', 'PKCS12',
      '-deststorepass', storepass, '-destkeypass', storepass,
    ])
    const pkcs = ['pkcs12', '-in', p12, '-nodes', '-passin', `pass:${storepass}`, '-out', pem]
    if (!run(openssl, pkcs, true)) run(openssl, [...pkcs, '-legacy'])
    run(openssl, ['x509', '-in', pem, '-out', cert])
    for (const dir of [signDebug, signRelease]) {
      fs.mkdirSync(dir, { recursive: true })
      fs.copyFileSync(pem, path.join(dir, 'private.pem'))
      fs.copyFileSync(cert, path.join(dir, 'certificate.pem'))
    }
  } finally {
    fs.rmSync(tmp, { recursive: true, force: true })
  }
}

function findTool(name, extraDir) {
  const exe = process.platform === 'win32' ? `${name}.exe` : name
  if (extraDir && fs.existsSync(path.join(extraDir, exe))) return path.join(extraDir, exe)
  const probe = spawnSync(name, ['-help'], { stdio: 'ignore', shell: false })
  if (!probe.error) return name
  fail(`Không tìm thấy ${name} trong PATH`)
}

function run(cmd, cmdArgs, allowFail) {
  const r = spawnSync(cmd, cmdArgs, { stdio: allowFail ? 'pipe' : 'inherit', shell: false })
  if (r.status !== 0) {
    if (allowFail) return false
    fail(`${path.basename(cmd)} lỗi`)
  }
  return true
}

function parseArgs(list) {
  const out = {}
  for (let i = 0; i < list.length; i++) {
    const a = list[i]
    if (!a.startsWith('--')) continue
    const key = a.slice(2)
    const next = list[i + 1]
    if (next === undefined || next.startsWith('--')) out[key] = true
    else {
      out[key] = next
      i++
    }
  }
  return out
}

function fail(msg) {
  console.error('✗ ' + msg)
  process.exit(1)
}

/** Icon 192×192: nền đen, vòng tròn xanh, mũi tên trắng. PNG RGBA. */
function makeLogo(size) {
  const raw = Buffer.alloc((size * 4 + 1) * size)
  const c = size / 2
  for (let y = 0; y < size; y++) {
    raw[y * (size * 4 + 1)] = 0
    for (let x = 0; x < size; x++) {
      const dx = x - c
      const dy = y - c
      const r = Math.sqrt(dx * dx + dy * dy)
      let px = [0, 0, 0, 0]
      if (r < c - 2) px = [16, 16, 16, 255]
      if (r < c - 2 && r > c - 16) px = [0, 229, 255, 255]
      // mũi tên dẫn đường: tam giác hướng lên
      const ty = (y - c * 0.45) / (c * 1.0)
      if (ty >= 0 && ty <= 1 && Math.abs(dx) <= ty * c * 0.5 && !(ty > 0.75 && Math.abs(dx) < (ty - 0.75) * c * 1.6)) {
        px = [255, 255, 255, 255]
      }
      raw.set(px, y * (size * 4 + 1) + 1 + x * 4)
    }
  }
  const chunk = (type, data) => {
    const len = Buffer.alloc(4)
    len.writeUInt32BE(data.length)
    const td = Buffer.concat([Buffer.from(type, 'ascii'), data])
    const crc = Buffer.alloc(4)
    crc.writeUInt32BE(crc32(td) >>> 0)
    return Buffer.concat([len, td, crc])
  }
  const ihdr = Buffer.alloc(13)
  ihdr.writeUInt32BE(size, 0)
  ihdr.writeUInt32BE(size, 4)
  ihdr[8] = 8
  ihdr[9] = 6
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ])
}

function crc32(buf) {
  let crc = ~0
  for (let i = 0; i < buf.length; i++) {
    crc ^= buf[i]
    for (let k = 0; k < 8; k++) crc = (crc >>> 1) ^ (0xedb88320 & -(crc & 1))
  }
  return ~crc
}
