import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import path from 'node:path'

const root = path.resolve(import.meta.dirname, '..')
const distributionPath = path.join(root, 'distribution.json')
const distribution = JSON.parse(await fs.readFile(distributionPath, 'utf8'))
const original = distribution.servers.find(server => server.id === 'AliceCrimeScene-26.2')
const base = distribution.servers.find(server => server.id === 'AliceGameLand-26.2')
assert.ok(original && base, 'Crime Scene and GameLand entries are required')

const id = 'AliceCrimeScene2-26.2'
const name = '혜안져스 크라임씬2'
const address = 'alicehiyam-oracle.dreamcraft.kr:25569'
const asset = 'crime-scene2-servers.dat'
const basePaths = new Set(base.modules.map(module => module.artifact?.path).filter(Boolean))
const modules = structuredClone(original.modules.filter(module =>
    module.type === 'NeoForge' || basePaths.has(module.artifact?.path)
))
for (const destination of ['servers.dat', 'options.txt', 'resourcepacks/pack.zip']) {
    assert.ok(modules.some(module => module.artifact?.path === destination), destination)
}
assert.ok(modules.some(module => module.artifact?.path?.startsWith('mods/camera-neoforge-')))

const existing = distribution.servers.find(server => server.id === id)
if (!existing) {
    const parts = distribution.version.split('.').map(Number)
    assert.ok(parts.length === 3 && parts.every(Number.isInteger), 'Invalid distribution version')
    parts[2]++
    distribution.version = parts.join('.')
}
const releaseTag = 'crime-scene2-v' + distribution.version
const releaseBase = 'https://github.com/AliceGameLand/AliceGameLand-Distribution/releases/download/' + releaseTag

function nbtString(value) {
    const bytes = Buffer.from(value, 'utf8')
    const length = Buffer.alloc(2)
    length.writeUInt16BE(bytes.length)
    return Buffer.concat([length, bytes])
}
const compound = Buffer.from([10, 0, 0])
const serverList = Buffer.concat([
    compound,
    Buffer.from([9]), nbtString('servers'),
    Buffer.from([10, 0, 0, 0, 1]),
    Buffer.from([8]), nbtString('name'), nbtString(name),
    Buffer.from([8]), nbtString('ip'), nbtString(address),
    Buffer.from([0, 0]),
])
const serverListModule = modules.find(module => module.artifact?.path === 'servers.dat')
serverListModule.artifact = { size: serverList.length, url: releaseBase + '/' + asset, path: 'servers.dat' }

const server = {
    ...original,
    id, name, address, modules,
    discord: { ...original.discord, shortId: name, largeImageText: name },
    version: '1.0.0',
    mainServer: false,
}
if (existing) {
    assert.deepEqual(existing, server, 'Existing Crime Scene 2 entry differs')
} else {
    distribution.servers.splice(distribution.servers.indexOf(original) + 1, 0, server)
}

const stage = path.join(root, 'crime-scene2-release-assets')
await fs.mkdir(stage, { recursive: true })
await fs.writeFile(path.join(stage, asset), serverList)
await fs.writeFile(path.join(stage, 'distribution.json'), JSON.stringify(distribution, null, 2) + '\n')
console.log(`Prepared ${id} at ${address} for ${releaseTag}`)
