#!/usr/bin/env python3
"""Run disposable cockpit fixtures with pinned local artifacts, optionally with a copied modpack.

Server: --profile legacy-163 --teutonlib ../TeutonLib/build/libs/teutonlib-1.6.3.jar
Client: add --client --world-metadata build/cockpit-audit/legacy-163/game/world/level.dat
New radar: add --radar-jar /path/to/official/create_radar-5.0.3-1.21.1.jar
All worlds, dependency sets, manifests, hashes, logs and results stay under build/cockpit-audit/.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import signal
import socket
import struct
import subprocess
import time
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def mod_ids(jar: Path) -> set[str]:
    with zipfile.ZipFile(jar) as archive:
        for name in ('META-INF/neoforge.mods.toml', 'META-INF/mods.toml'):
            if name in archive.namelist():
                return {mod['modId'] for mod in tomllib.loads(archive.read(name).decode())['mods']}
    return set()


class Rcon:
    def __init__(self, port: int, password: str):
        self.connection = socket.create_connection(('127.0.0.1', port), timeout=10)
        self.request(3, password)

    def request(self, kind: int, body: str) -> str:
        def exact(size: int) -> bytes:
            data = b''
            while len(data) < size:
                block = self.connection.recv(size - len(data))
                if not block:
                    raise RuntimeError('RCON connection closed')
                data += block
            return data
        packet = struct.pack('<ii', 42, kind) + body.encode() + b'\0\0'
        self.connection.sendall(struct.pack('<i', len(packet)) + packet)
        response = exact(struct.unpack('<i', exact(4))[0])
        if struct.unpack('<i', response[:4])[0] != 42:
            raise RuntimeError('RCON rejected request')
        return response[8:-2].decode()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--profile', required=True)
    parser.add_argument('--teutonlib', required=True, type=Path)
    parser.add_argument('--radar-jar', type=Path)
    parser.add_argument('--no-radar', action='store_true')
    parser.add_argument('--pack-mods', type=Path)
    parser.add_argument('--client', action='store_true')
    parser.add_argument('--graphstudio-exports', type=Path, help='Run Lua and GraphPack exports in the mounted CraftOS computers')
    parser.add_argument('--overlays', action='store_true', help='Exercise console models and live resource pack reloads in the client')
    parser.add_argument('--flywheel-off', action='store_true')
    parser.add_argument('--world-metadata', type=Path)
    parser.add_argument('--timeout', type=int, default=240)
    parser.add_argument('--native-self-test', action='store_true')
    parser.add_argument('--firepower-self-test', metavar='VARIANT', help='Run the packaged Firepower opt-in native fixture from --pack-mods')
    args = parser.parse_args()
    if not re.fullmatch(r'[a-z0-9-]+', args.profile):
        parser.error('profile must contain lowercase letters, digits or hyphens')
    if args.no_radar and args.radar_jar:
        parser.error('choose --no-radar or --radar-jar')
    if args.client and not args.world_metadata:
        parser.error('--client requires disposable --world-metadata')
    if args.graphstudio_exports and (not args.client or not args.pack_mods or args.overlays):
        parser.error('--graphstudio-exports requires --client and --pack-mods with CCVisual')
    if args.overlays and not args.client:
        parser.error('--overlays requires --client')
    report = ROOT / 'build/cockpit-audit' / args.profile
    report.mkdir(parents=True, exist_ok=False)
    game = report / 'game'
    deps = report / 'dependencies'
    deps.mkdir(); game.mkdir()
    for jar in (ROOT / 'libs').glob('*.jar'):
        if not jar.name.startswith('teutonlib-'):
            shutil.copy2(jar, deps / jar.name)
    library = args.teutonlib.resolve(strict=True)
    shutil.copy2(library, deps / library.name)
    manifest = json.loads((ROOT / 'libs/dependencies.json').read_text())
    for dep in manifest['dependencies']:
        if dep['modId'] == 'teutonlib':
            with zipfile.ZipFile(library) as archive:
                metadata = tomllib.loads(archive.read('META-INF/neoforge.mods.toml').decode())
            dep.update(version=metadata['mods'][0]['version'], filenamePattern=re.escape(library.name),
                       filenameExamples=[library.name], sha256=sha256(library), source=str(library))
    manifest_path = report / 'dependencies.json'
    manifest_path.write_text(json.dumps(manifest, indent=2) + '\n')
    reserved = set()
    for jar in deps.glob('*.jar'):
        reserved.update(mod_ids(jar))
    reserved.update({'cc_aeroworks', 'cc_aeroworks_radarcompat', 'cc_aeroworks_ctfcompat', 'kotlinforforge'})
    if args.radar_jar or args.no_radar:
        reserved.add('create_radar')
    pack_files = []
    pack_ids = set()
    if args.pack_mods:
        mods = game / 'mods'; mods.mkdir()
        for jar in sorted(args.pack_mods.resolve(strict=True).glob('*.jar')):
            # The original all-in-one language provider has no mod IDs. ModDev
            # already supplies the same pinned Kotlin runtime as split modules.
            if jar.name.lower().startswith('kotlinforforge-'):
                continue
            identities = mod_ids(jar)
            if identities & reserved:
                continue
            shutil.copy2(jar, mods / jar.name)
            pack_files.append({'name': jar.name, 'sha256': sha256(jar)})
            pack_ids.update(identities)
        configs = args.pack_mods.resolve().parent / 'config'
        if configs.is_dir():
            shutil.copytree(configs, game / 'config', dirs_exist_ok=True)
    init = report / 'isolated.gradle'
    radar_setup = ''
    if args.radar_jar or args.no_radar:
        radar_setup = "configurations.configureEach { exclude group: 'curse.maven', module: 'create-radars-1152836' }\n"
        if args.radar_jar:
            radar = args.radar_jar.resolve(strict=True)
            radar_setup += f"dependencies.add('localRuntime', files({json.dumps(str(radar))}))\n"
    # Keep the copied pack's optional versions instead of adding a second development baseline.
    optional_modules = {'create_radar': ('curse.maven', 'create-radars-1152836'),
        'create_train_functionality': ('curse.maven', 'create-train-functionality-1724970'),
        'createdieselgenerators': ('curse.maven', 'create-diesel-generators-869316'),
        'createbigcannons': ('curse.maven', 'create-big-cannons-646668'),
        'ritchiesprojectilelib': ('curse.maven', 'ritchies-projectile-library-1279407'),
        'neat': ('curse.maven', 'neat-238372')}
    for identity, (group, module) in optional_modules.items():
        if identity in pack_ids:
            radar_setup += ("configurations.configureEach { if (name.toLowerCase().contains('runtime')) "
                f"exclude group: '{group}', module: '{module}' }}\n")
    if 'jei' in pack_ids:
        radar_setup += "configurations.configureEach { if (name.toLowerCase().contains('runtime')) exclude group: 'mezz.jei' }\n"
    mode = 'client' if args.client else 'smokeServer'
    heap_setup = "jvmArgument('-Xmx6G')" if args.pack_mods else ''
    client_setup = "systemProperty('ccaeroworks.cockpitServerTest', 'true')\n" if args.native_self_test else ''
    if args.firepower_self_test:
        if args.client or 'cbc_firepower_components' not in pack_ids:
            parser.error('--firepower-self-test requires a server and --pack-mods containing the packaged port')
        client_setup = "systemProperty('cbcfpc.radarSelfTest', 'true')\n" + f"systemProperty('cbcfpc.radarTestVariant', {json.dumps(args.firepower_self_test)})\n"
    if args.client:
        save = game / 'saves/Cockpit'; save.mkdir(parents=True)
        shutil.copy2(args.world_metadata.resolve(strict=True), save / 'level.dat')
        (game / 'options.txt').write_text('onboardAccessibility:false\npauseOnLostFocus:false\nfullscreen:false\n'
            'enableVsync:false\nrenderDistance:3\nsimulationDistance:3\nmaxFps:60\n')
        (game / 'config').mkdir(exist_ok=True)
        (game / 'config/fml.toml').write_text('earlyWindowControl = false\n')
        if args.flywheel_off:
            (game / 'config/flywheel-client.toml').write_text('backend = "flywheel:off"\n')
        client_setup = "programArgument('--quickPlaySingleplayer'); programArgument('Cockpit')\n" \
            + "systemProperty('ccaeroworks.cockpitClientTest', 'true')\n"
        if args.graphstudio_exports:
            export_path = args.graphstudio_exports.resolve(strict=True)
            (game / 'config/cc_aeroworks-server.toml').write_text('[display]\nuseGlobalResolution = false\n')
            client_setup += f"systemProperty('ccaeroworks.graphstudioExports', {json.dumps(str(export_path))})\n"
        if args.flywheel_off:
            client_setup += "systemProperty('ccaeroworks.cockpitFlywheelOff', 'true')\n"
        if args.overlays:
            client_setup += "systemProperty('ccaeroworks.cockpitOverlayTest', 'true')\n"
    init.write_text('allprojects { afterEvaluate {\n' + radar_setup + f'''
        neoForge.runs.getByName('{mode}').with {{
            gameDirectory = file({json.dumps(str(game))})
            systemProperty('ccaeroworks.cockpitTests', 'true')
            systemProperty('ccaeroworks.cockpitResultFile', {json.dumps(str(game / 'cockpit-result.txt'))})
            {heap_setup}
            {client_setup}
        }}
    }} }}
    ''')
    with socket.socket() as port_socket:
        port_socket.bind(('127.0.0.1', 0)); port = port_socket.getsockname()[1]
    password = secrets.token_hex(16)
    (game / 'eula.txt').write_text('eula=true\n')
    (game / 'server.properties').write_text(
        f'server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nenable-rcon=true\n'
        f'rcon.port={port}\nrcon.password={password}\nbroadcast-rcon-to-ops=false\n'
        'level-type=minecraft:flat\ngenerate-structures=false\nview-distance=2\nsimulation-distance=2\n')
    with (game / 'server.properties').open('a') as properties:
        properties.write('generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},'
            '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],'
            '"biome":"minecraft:plains"}\n')
    command = ['./gradlew', 'runClient' if args.client else 'runSmokeServer', '-PcockpitTests',
               f'-Pmod_dependency_dir={deps}', f'-Pmod_dependency_manifest={manifest_path}',
               '-I', str(init), '--offline', '--max-workers=2', '--no-daemon', '--console=plain', '--no-configuration-cache']
    result = {'passed': False, 'profile': args.profile, 'command': command,
              'commit': subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip(),
              'diffSha256': hashlib.sha256(subprocess.check_output(['git', 'diff'], cwd=ROOT)).hexdigest(),
              'dependencies': [{'name': p.name, 'sha256': sha256(p)} for p in sorted(deps.glob('*.jar'))],
              'packFiles': pack_files, 'checks': []}
    if args.radar_jar:
        result['radarArtifact'] = {'name': radar.name, 'sha256': sha256(radar)}
    process = None
    connection = None
    start = time.monotonic()
    try:
        with (report / 'console.log').open('w') as output:
            process = subprocess.Popen(command, cwd=ROOT, stdout=output, stderr=subprocess.STDOUT,
                                       start_new_session=True)
            deadline = start + args.timeout
            while time.monotonic() < deadline:
                log = (report / 'console.log').read_text(errors='replace')
                if args.client:
                    if process.poll() is not None:
                        assert process.returncode == 0, f'Client exited {process.returncode}; inspect console.log'
                        checks = (game / 'cockpit-result.txt').read_text()
                        assert checks.startswith('PASS '), checks
                        if args.graphstudio_exports:
                            exports = json.loads((game / 'graphstudio-exports.json').read_text())
                            assert exports['result'] == 'PASS', exports
                            for name in ('wired-lua', 'wired-graphpack', 'embedded-lua', 'embedded-graphpack', 'embedded-touch-tap', 'embedded-touch-draw'):
                                assert (game / f'screenshots/{name}.png').is_file(), name
                            result['checks'].extend((checks, exports))
                            break
                        if args.overlays:
                            overlay_checks = (game / 'console-pack-result.txt').read_text()
                            assert overlay_checks.startswith('PASS '), overlay_checks
                            for phase in ('default', 'desk_texture', 'stand_model', 'restored'):
                                for scene in ('world', 'preview'):
                                    assert (game / f'screenshots/console-{phase}-{scene}.png').is_file(), (phase, scene)
                            result['checks'].extend((checks, overlay_checks))
                            break
                        assert (game / 'screenshots/cockpit-42.png').is_file(), 'Client screenshot missing'
                        if 'radar=MODERN_MONITOR' in checks:
                            assert re.search(r'stage=D31_NATIVE_RENDER_OK .*desk=BlockPos\{x=5,', log), 'Shared ingress observer never reached the native monitor renderer'
                            assert 'stage=D99_NATIVE_RENDER_EXCEPTION' not in log, 'Native renderer raised an exception'
                            assert (game / 'screenshots/cockpit-radar-native.png').is_file(), 'Native radar screenshot missing'
                        result['checks'].append(checks)
                        result['checks'].append((game / 'cockpit-renderer.txt').read_text())
                        break
                elif args.firepower_self_test and process.poll() is not None:
                    legacy = args.firepower_self_test == 'legacy-fire' and 'CBCFPC_RADAR_LEGACY_TEST PASS' in log and 'CBCFPC_LEGACY_FIRE_TEST PASS' in log
                    assert 'CBCFPC_RADAR_SELF_TEST FAIL' not in log and ('CBCFPC_RADAR_SELF_TEST PASS' in log or legacy or args.no_radar and 'CBCFPC_RADAR_ABSENT_TEST PASS' in log), 'Packaged Firepower fixture failed; inspect console.log'
                    assert process.returncode == 0, process.returncode
                    result['checks'].extend(line for line in log.splitlines() if 'CBCFPC_' in line and ' PASS ' in line)
                    break
                elif args.native_self_test and process.poll() is not None:
                    result_file = game / 'cockpit-result.txt'
                    assert result_file.is_file(), f'Runtime exited {process.returncode} before fixture results; inspect {report / "console.log"}'
                    checks = result_file.read_text()
                    assert checks.startswith('PASS '), checks
                    assert process.returncode == 0, process.returncode
                    result['checks'].append(checks)
                    break
                elif not args.native_self_test and not args.firepower_self_test and re.search(r'Done \([^)]+\)! For help', log):
                    connection = Rcon(port, password)
                    checks = connection.request(2, 'cockpit_compat_test')
                    assert checks.startswith('PASS '), checks
                    result['checks'].append(checks)
                    result['checks'].append(connection.request(2, 'teutonlib cso status'))
                    result['checks'].append(connection.request(2, 'stop'))
                    process.wait(timeout=60)
                    break
                elif process.poll() is not None:
                    raise RuntimeError(f'Process exited before server readiness: {process.returncode}')
                time.sleep(.5)
            else:
                raise TimeoutError(f'Profile exceeded {args.timeout}s')
            assert process.returncode == 0, f'Exit {process.returncode}'
            result.update(passed=True, exitCode=process.returncode)
    except BaseException as failure:
        result['failure'] = repr(failure)
        raise
    finally:
        if connection:
            if process and process.poll() is None:
                try:
                    connection.request(2, 'stop')
                    process.wait(timeout=30)
                except (OSError, RuntimeError, subprocess.TimeoutExpired):
                    pass
            connection.connection.close()
        if process and process.poll() is None:
            os.killpg(process.pid, signal.SIGTERM)
            try:
                process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid, signal.SIGKILL); process.wait()
        result['elapsedSeconds'] = round(time.monotonic() - start, 2)
        (report / 'result.json').write_text(json.dumps(result, indent=2, ensure_ascii=False) + '\n')
        print(json.dumps({k: result[k] for k in ('profile', 'passed', 'checks')}, ensure_ascii=False), flush=True)
        print(report, flush=True)


if __name__ == '__main__':
    main()
