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
const existing = distribution.servers.find(server => server.id === id)
const name = existing?.name ?? '혜안져스 크라임씬2'
const address = 'alicehiyam-oracle.dreamcraft.kr:25566'
const asset = 'crime-scene2-servers.dat'
const iconAsset = 'crime-scene2.png'
const releases = 'https://github.com/AliceGameLand/AliceGameLand-Distribution/releases/download/'
const icon = `${releases}crime-scene2-mods-icon-v1.0.273/${iconAsset}`
const retiredPaths = new Set([
    'mods/cushionbackport-26.2-NeoForge-1.0.5.jar',
    'mods/emotecraft-for-MC26.2-3.4.0-b.build.162.jar',
    'mods/PlayerAnimationLibMerged-1.2.6+mc.26.2.jar',
    'config/cushionbackport.json',
    'config/emotecraft.json',
])
const basePaths = new Set(base.modules.map(module => module.artifact?.path).filter(Boolean))
const previousModules = existing?.modules ?? original.modules.filter(module =>
    module.type === 'NeoForge' || (module.artifact?.path !== 'resourcepacks/pack.zip' && basePaths.has(module.artifact?.path))
)
const modules = structuredClone(previousModules.filter(({ artifact }) =>
    !retiredPaths.has(artifact?.path) && !artifact?.path?.startsWith('emotes/')
))
for (const destination of ['servers.dat', 'options.txt']) {
    assert.ok(modules.some(module => module.artifact?.path === destination), destination)
}
assert.ok(modules.some(module => module.artifact?.path?.startsWith('mods/camera-neoforge-')))

function nextPatch(version) {
    const parts = version.split('.').map(Number)
    assert.ok(parts.length === 3 && parts.every(Number.isInteger), 'Invalid distribution version')
    parts[2]++
    return parts.join('.')
}
const addressChanged = existing?.address !== address
const serverChanged = addressChanged || existing?.icon !== icon || existing?.discord?.largeImageKey !== icon || modules.length !== previousModules.length
if (serverChanged) distribution.version = nextPatch(distribution.version)
const releaseTag = 'crime-scene2-v' + distribution.version
const releaseBase = releases + releaseTag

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
if (addressChanged) {
    serverListModule.artifact = { size: serverList.length, url: releaseBase + '/' + asset, path: 'servers.dat' }
}

const server = existing ?? {
    ...original,
    id, name, address, icon, modules,
    discord: { shortId: name, largeImageText: name, largeImageKey: icon },
    version: '1.0.0',
    mainServer: false,
}
if (existing && serverChanged) {
    existing.address = address
    existing.icon = icon
    existing.discord.largeImageKey = icon
    existing.modules = modules
    existing.version = nextPatch(existing.version)
}
if (!existing) {
    distribution.servers.splice(distribution.servers.indexOf(original) + 1, 0, server)
}

const stage = path.join(root, 'crime-scene2-release-assets')
await fs.mkdir(stage, { recursive: true })
await fs.copyFile(path.join(root, 'server-icons', iconAsset), path.join(stage, iconAsset))
await fs.writeFile(path.join(stage, asset), serverList)
await fs.writeFile(path.join(stage, 'distribution.json'), JSON.stringify(distribution, null, 2) + '\n')
console.log(`Prepared ${id} at ${address} in distribution ${distribution.version}`)
