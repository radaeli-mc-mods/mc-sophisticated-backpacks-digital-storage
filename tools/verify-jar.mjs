import fs from 'node:fs';
import zlib from 'node:zlib';
import assert from 'node:assert/strict';

const [jarPath, minecraft, loader, java, modId, modVersion] = process.argv.slice(2);
assert(jarPath && modVersion, 'Usage: node verify-jar.mjs jar minecraft loader java modId modVersion');
const zip = fs.readFileSync(jarPath);
let end = zip.length - 22;
while (end >= Math.max(0, zip.length - 65557) && zip.readUInt32LE(end) !== 0x06054b50) end--;
assert(end >= 0, 'Missing ZIP central directory');
const entries = new Map();
let offset = zip.readUInt32LE(end + 16);
for (let index = 0; index < zip.readUInt16LE(end + 10); index++) {
  assert.equal(zip.readUInt32LE(offset), 0x02014b50, 'Invalid ZIP directory entry');
  const method = zip.readUInt16LE(offset + 10), size = zip.readUInt32LE(offset + 20);
  const nameLength = zip.readUInt16LE(offset + 28), extraLength = zip.readUInt16LE(offset + 30), commentLength = zip.readUInt16LE(offset + 32);
  const name = zip.subarray(offset + 46, offset + 46 + nameLength).toString('utf8');
  const local = zip.readUInt32LE(offset + 42);
  assert.equal(zip.readUInt32LE(local), 0x04034b50, 'Invalid local ZIP entry');
  const start = local + 30 + zip.readUInt16LE(local + 26) + zip.readUInt16LE(local + 28);
  const compressed = zip.subarray(start, start + size);
  assert(!entries.has(name), `Duplicate ZIP path: ${name}`);
  assert(method === 0 || method === 8, `Unsupported ZIP compression: ${method}`);
  entries.set(name, method === 8 ? zlib.inflateRawSync(compressed) : compressed);
  offset += 46 + nameLength + extraLength + commentLength;
}
const read = name => { assert(entries.has(name), `Missing ${name}`); return entries.get(name).toString('utf8'); };
const packagePath = 'com/radaeli/sophisticatedbackpacksdigitalstoragesexpansion/';
assert(entries.has(packagePath + 'SophisticatedBackpacksDigitalStoragesExpansion.class'), 'Missing entry point');
for (const [name, contents] of entries) {
  if (name.endsWith('.jar')) assert(loader === 'forge' && name.toLowerCase().includes('mixinextras'), `Bundled JAR dependency: ${name}`);
  assert(!['org/cyclops/', 'de/scc/', 'appeng/', 'com/refinedmods/', 'com/tom/', 'net/p3pp3rf1y/', 'guideme/'].some(prefix => name.startsWith(prefix)), `Bundled dependency: ${name}`);
  assert(!name.includes('digitalstorage_tests') && !name.includes('UpgradeNetworkGameTests') && !name.includes('RealNetworks.class'), `Bundled integration fixture: ${name}`);
  assert(!name.startsWith(packagePath + 'junit/') && !name.includes('digitalstorage_junit'), 'Bundled JUnit fixture: ' + name);
  assert(!name.startsWith(packagePath + 'gametest/'), `Bundled GameTest package: ${name}`);
  if (name.startsWith(packagePath) && name.endsWith('.class')) {
    assert.equal(contents.readUInt32BE(0), 0xcafebabe, `Invalid class: ${name}`);
    assert(contents.readUInt16BE(6) <= Number(java) + 44, `Wrong bytecode target: ${name}`);
  }
}
const metadata = read(loader === 'forge' ? 'META-INF/mods.toml' : 'META-INF/neoforge.mods.toml');
assert(metadata.includes(`modId="${modId}"`), 'Wrong mod ID');
assert(metadata.includes(`version="${modVersion}+${minecraft}"`), 'Wrong mod version');
assert(metadata.includes(minecraft), 'Missing Minecraft version');
assert(!metadata.includes('${'), 'Unexpanded metadata');
JSON.parse(read('pack.mcmeta'));
assert(metadata.includes(`modId="${loader}"`), 'Missing loader dependency');
JSON.parse(read(`data/${modId}/${loader === 'forge' ? 'recipes' : 'recipe'}/unlink_upgrade.json`));
// Check every local model and texture reference, including linked states and animation canvases.
const requireReference = (id, directory, suffix) => {
  if (typeof id === 'string' && id.startsWith(modId + ':')) {
    assert(entries.has(`assets/${modId}/${directory}/${id.slice(modId.length + 1)}${suffix}`), `Missing asset reference: ${id}`);
  }
};
const checkDefinition = model => {
  if (typeof model?.model === 'string') requireReference(model.model, 'models', '.json');
  if (model?.fallback) checkDefinition(model.fallback);
  for (const entry of model?.entries ?? []) checkDefinition(entry.model);
};
for (const [name] of entries) {
  if (name.startsWith(`assets/${modId}/models/`) && name.endsWith('.json')) {
    const model = JSON.parse(read(name));
    requireReference(model.parent, 'models', '.json');
    for (const texture of Object.values(model.textures ?? {})) requireReference(texture, 'textures', '.png');
    for (const override of model.overrides ?? []) requireReference(override.model, 'models', '.json');
  }
  if (name.startsWith(`assets/${modId}/items/`) && name.endsWith('.json')) checkDefinition(JSON.parse(read(name)).model);
}
const recipes = loader === 'forge' ? 'recipes' : 'recipe';
const tag = JSON.parse(read(`data/sophisticatedbackpacks/tags/${loader === 'forge' ? 'items' : 'item'}/upgrade.json`));
const en = JSON.parse(read(`assets/${modId}/lang/en_us.json`)), pt = JSON.parse(read(`assets/${modId}/lang/pt_br.json`));
const integratedSupported = minecraft === '26.1.2' || minecraft === '1.21.1' || (minecraft === '1.20.1' && loader === 'forge');
if (integratedSupported) {
  for (const name of ['IntegratedDynamicsStorageAdapter', 'IntegratedDynamicsFluidStorageAdapter', 'IntegratedDynamicsAccessPolicy', 'IntegratedDynamicsLinkDiscovery']) {
    assert(entries.has(packagePath + `storage/${name}.class`), `Missing Integrated foundation: ${name}`);
  }
  for (const backend of ['integrateddynamics', 'integratedtunnels']) {
    const optionalDeclaration = loader === 'forge' ? 'mandatory=false' : 'type="optional"';
    assert(metadata.split('[[dependencies.').some(section => section.includes(`modId="${backend}"`) && section.includes(optionalDeclaration)), `Integrated dependency is not optional: ${backend}`);
  }
  for (const locale of [en, pt]) for (const suffix of ['', '.short']) {
    assert.equal(locale[`backend.${modId}.integrateddynamics${suffix}`], suffix ? 'ID' : 'Integrated Dynamics');
  }
}
// Connection diagnostics ship on every target.
for (const name of ['ConnectionDiagnosticsPayload', 'ConnectionDiagnosticsService', 'ConnectionHealthState']) {
  assert(entries.has(packagePath + `diagnostics/${name}.class`), `Missing connection diagnostics class: ${name}`);
}
const diagnosticsKeys = [
  'checking',
  'state.connected',
  'state.partial_insert',
  'state.partial_extract',
  'state.quarantined',
  'state.out_of_range',
  'state.wrong_dimension',
  'state.no_power',
  'state.network_offline',
  'state.chunk_unloaded',
  'state.dimension_unavailable',
  'state.endpoint_missing',
  'state.access_denied',
  'state.backend_missing',
  'state.incompatible',
  'state.unreachable',
  'hint.out_of_range',
  'hint.wrong_dimension',
  'hint.no_power',
  'hint.network_offline',
  'hint.chunk_unloaded',
  'hint.dimension_unavailable',
  'hint.endpoint_missing',
  'hint.access_denied',
  'hint.backend_missing',
  'hint.incompatible',
  'hint.unreachable'];
for (const locale of [en, pt]) for (const key of diagnosticsKeys) {
  assert(locale[`gui.${modId}.diagnostics.${key}`], `Missing diagnostics translation: ${key}`);
}
const stripKey = backend => backend === 'integrateddynamics' ? 'id' : backend;
// Remote Terminal ships on every target; 26.1.2 verifies it with the full linked-state/animation checks below.
const upgradeNames = ['deposit','restock','pickup','magnet','refill','feeding','alchemy','pump','xp_pump','battery','auto_smelting','crafting'];
if (minecraft === '26.1.2') upgradeNames.push('terminal');
for (const upgrade of upgradeNames) {
  const item = `remote_${upgrade}_upgrade`;
  assert(tag.values.includes(`${modId}:${item}`), `Missing upgrade tag: ${item}`);
  JSON.parse(read(`data/${modId}/${recipes}/${item}.json`));
  JSON.parse(read(`assets/${modId}/models/item/${item}.json`));
  if (integratedSupported) {
    const backends = ['ae2', 'refinedstorage', 'toms_storage', 'scc', 'integrateddynamics'];
    const model = JSON.parse(read(`assets/${modId}/models/item/${item}.json`));
    if (minecraft !== '26.1.2') assert.equal(model.overrides.length, 6, `Expected five backends and a canvas: ${item}`);
    for (const [index, backend] of backends.entries()) {
      if (minecraft !== '26.1.2') assert.equal(model.overrides[index].predicate[`${modId}:network`], index + 1);
      if (minecraft !== '26.1.2') assert.equal(model.overrides[index].model, `${modId}:item/${item}_linked_${backend}`);
      for (const previous of ['unlinked', ...backends]) {
        const path = `assets/${modId}/textures/link_animation/${item}/${stripKey(previous)}_to_${stripKey(backend)}.png`;
        const strip = entries.get(path);
        assert(strip && strip.readUInt32BE(16) === 16 && strip.readUInt32BE(20) === 400, `Invalid 25-frame transition strip: ${path}`);
      }
    }
    if (minecraft !== '26.1.2') assert.equal(model.overrides.at(-1).predicate[`${modId}:link_frame`], 1);
  }
  assert(en[`item.${modId}.${item}`] && pt[`item.${modId}.${item}`], `Missing translation: ${item}`);
  if (minecraft === '26.1.2') {
    const definition = JSON.parse(read(`assets/${modId}/items/${item}.json`));
    for (const [index, backend] of ['ae2','refinedstorage','toms_storage','scc','integrateddynamics','canvas'].entries()) {
      const entry = definition.model.entries[index];
      assert.equal(entry.threshold, index + 1, 'Wrong linked-state index');
      assert.equal(entry.model.model, modId + ':item/' + item + (backend === 'canvas' ? '_link_canvas' : '_linked_' + backend));
    }
    assert.equal(definition.model.property, `${modId}:linked_state`);
    assert.equal(definition.model.entries.length, 6, `Missing linked or animation models: ${item}`);
  }
}
if (minecraft !== '26.1.2') {
  // Remote Terminal (TERMINAL plan): the item, its recipe, tag, model and translations ship on every loader.
  const item = 'remote_terminal_upgrade';
  assert(tag.values.includes(`${modId}:${item}`), `Missing upgrade tag: ${item}`);
  JSON.parse(read(`data/${modId}/${recipes}/${item}.json`));
  JSON.parse(read(`assets/${modId}/models/item/${item}.json`));
  assert(en[`item.${modId}.${item}`] && pt[`item.${modId}.${item}`], `Missing translation: ${item}`);
  assert(entries.has(packagePath + 'upgrade/RemoteTerminalUpgradeContainer.class'), 'Missing Remote Terminal container');
}
assert(entries.has(packagePath + 'upgrade/RemoteTerminalUpgradeContainer.class'), 'Missing Remote Terminal container');
const mixins = JSON.parse(read(`${modId}.mixins.json`));
for (const name of ['PickupContextMixin','MagnetUpgradeWrapperAccessor','ItemEntityPickupDelayAccessor','BackpackFluidCapabilityMixin','BackpackEnergyCapabilityMixin','AlchemyDefinitionsAccessor']) {
  assert(mixins.mixins.includes(name), `Missing Mixin: ${name}`);
  assert(entries.has(packagePath + 'mixin/' + name + '.class'), `Missing Mixin class: ${name}`);
}
const terminalClientMixin = minecraft === '1.20.1' ? 'AbstractContainerScreenTerminalShiftMixin' : 'StorageScreenTerminalShiftMixin';
assert(mixins.mixins.includes('StorageContainerQuickMoveMixin'), 'Missing Mixin: StorageContainerQuickMoveMixin');
assert(entries.has(packagePath + 'mixin/StorageContainerQuickMoveMixin.class'), 'Missing Mixin class: StorageContainerQuickMoveMixin');
assert((mixins.client ?? []).includes('client.' + terminalClientMixin), `Missing client Mixin: ${terminalClientMixin}`);
assert(entries.has(packagePath + 'mixin/client/' + terminalClientMixin + '.class'), `Missing client Mixin class: ${terminalClientMixin}`);
console.log(`Verified ${loader} ${minecraft}: ${upgradeNames.length} upgrades, resources, metadata, bytecode and packaging`);
