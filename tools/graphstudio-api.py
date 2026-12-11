#!/usr/bin/env python3
"""Build/check the portable public Lua catalog from the in-game reference."""

import argparse
import collections
import json
import re
from pathlib import Path

from importlib.util import module_from_spec, spec_from_file_location

spec = spec_from_file_location("reference", Path(__file__).with_name("verify-api-reference.py"))
checker = module_from_spec(spec)
spec.loader.exec_module(checker)
ROOT = checker.ROOT
KOTLIN = ROOT / "src/main/kotlin/de/teutonstudio/ccaeroworks"
TARGET = ROOT / "src/main/resources/assets/cc_aeroworks/ccvisual.api.json"
SIGNATURE = re.compile(r'^([\w]+)\((.*)\) -> (.*?)(?: \[([^\]]+)\])?$')
REFERENCE = re.compile(r'(?ms)^        ApiReference\(\n +"([\w]+)", "([^"]+)",\s*\n? *"((?:[^"\\]|\\.)+)",(.*?)^        \)')
CALLBACKS = ["onTap", "onDraw", "onPointer", "onDoubleTap", "onHold"]

DESK = "ControlDesk"
HANDLES = {"desk_handle": "DeskHandle", "dock_handle": "DockHandle", "external_desk_handle": DESK,
           "peripheral_handle": "PeripheralHandle", "contraption_control_handle": "ContraptionControlHandle",
           "dashboard_controller_handle": "DashboardControllerHandle", "mobile_redstone_relay": "MobileRedstoneRelayHandle"}
PERIPHERALS = {"control_desk": DESK, "radar_control_desk": DESK,
               "contraption_control": "ContraptionControl", "dashboard_controller": "DashboardController"}

# A read can be evaluated on demand. Mutations with results still have an explicit step.
READ = re.compile(r"^(get|is|find|wrap|list|ls$|stat$|read$|exists$|resolve$|normalizedPosition$|"
                  r"position$|draw(?:Start|Delta|Direction|Speed|Samples|Ended|Identity)$)")

# Queue order mirrors the native producers, excluding the name inserted by os.pullEvent.
TOUCH = "socket:integer socketName:string moduleId:string x:integer y:integer width:integer height:integer u:number v:number"
POINTER = TOUCH.replace(" x:", " action:string x:") + (
    " handlerPath:string gestureId:integer sequence:integer startX:integer startY:integer "
    "deltaX:integer deltaY:integer isEnd:boolean directionU:number directionV:number speed:number samples:table[]"
)
POINTER = POINTER.replace(" u:number", " handlerPath:string u:number", 1).replace(" v:number handlerPath:string", " v:number")
CONSOLE = "deskId:string deskIndex:integer "
EVENTS = {
    "desk_input": "address:string socket:integer moduleId:string value:integer|nil channel:string socketName:string",
    "desk_touch": "address:string " + TOUCH,
    "desk_display_input": "address:string " + POINTER,
    "console_input": CONSOLE + "socket:integer socketName:string moduleId:string value:integer|nil channel:string handlerPath:string previousValue:integer|nil eventId:integer",
    "console_touch": CONSOLE + TOUCH + " blockX:integer blockY:integer blockZ:integer",
    "console_display_input": CONSOLE + POINTER.replace(" v:number", " v:number blockX:integer blockY:integer blockZ:integer", 1),
    "console_changed": "state:string members:integer revision:integer",
    "control_override": "action:string " + CONSOLE + "socket:integer socketName:string channel:string value:integer mode:string",
    "control_release": "deskId:string socket:integer socketName:string channel:string reason:string",
    "peripheral_attached": "address:string type:string",
    "peripheral_detached": "address:string type:string",
    "contraption_control": "address:string id:string mode:string enabled:boolean cause:string",
    "telemetry_added": "id:string revision:integer",
    "telemetry_changed": "id:string revision:integer",
    "telemetry_removed": "id:string",
    "dock_changed": "id:string state:string locked:boolean remoteSubLevelId:string",
    "remote_telemetry_changed": "dockId:string sourceId:string action:string revision:integer",
}


def split_types(text):
    """Split commas only at the outer level, keeping table<K,V> intact."""
    start = depth = 0
    for i, char in enumerate(text):
        if char in "<[(":
            depth += 1
        elif char in ">])":
            depth -= 1
        elif char == "," and depth == 0:
            yield text[start:i].strip()
            start = i + 1
    if text:
        yield text[start:].strip()


def field(text):
    name, kind = text.split(":", 1)
    return {"name": name.rstrip("?"), "type": kind.strip(), **({"optional": True} if name.endswith("?") else {})}


def source_methods(relative, name):
    return checker.kotlin_lua_methods((KOTLIN / relative).read_text(), name)


def make_catalog():
    manual = checker.CATALOG.read_text()
    display = re.findall(r'"([^"\n]+ -> [^"\n]+)"', manual.split("val references:")[0])
    scopes = {}
    for scope, label, availability, body in REFERENCE.findall(manual):
        module = re.search(r'moduleName = "([^"]+)"', body)
        required = re.search(r'requiredMod = "([^"]+)"', body)
        signatures = re.findall(r'"([^"\n]+ -> [^"\n]+)"', body)
        if "methods = displayMethods" in body:
            signatures = display + signatures
        source = re.search(r'ApiSourceContract\(\s*"([^"]+)",\s*"([^"]+)"', body)
        if source:
            methods = checker.kotlin_lua_methods((ROOT / source[1]).read_text(), source[2])
            expected = {SIGNATURE.fullmatch(s)[1] for s in signatures}
            assert methods - {"debugDisplayTouchLog"} == expected, (scope, methods ^ expected)
        scopes[scope] = (label, availability, module[1] if module else None, required[1] if required else None, signatures)
    assert len(scopes) == 13
    # CC:Tweaked exposes the alternative names declared in @LuaFunction as real calls.
    desk_source = checker.class_body((KOTLIN / "compat/computercraft/ControlDeskPeripheral.kt").read_text(), "ControlDeskPeripheral")
    for names in re.findall(r'@LuaFunction\(([^()]+)\)\s*fun', desk_source):
        aliases = re.findall(r'"([^"]+)"', names)
        if len(aliases) > 1:
            originals = [sig for sig in scopes["control_desk"][4] if sig.startswith(aliases[0] + "(")]
            assert originals, aliases[0]
            scopes["control_desk"][4].extend(alias + original[len(aliases[0]):] for alias in aliases[1:] for original in originals)
    moving_control = source_methods("contraption/MobileContraptionControlPeripheral.kt", "MobileContraptionControlPeripheral")
    control_signatures = scopes["contraption_control"][4]
    assert moving_control == {SIGNATURE.fullmatch(s)[1] for s in control_signatures}
    scopes["contraption_control_handle"] = ("ContraptionControl handle", "EMBEDDED · STATIONARY OR MOVING CONTRAPTION", None, None, control_signatures)
    scopes["dashboard_controller_handle"] = ("DashboardController handle", "EMBEDDED · CREATE: TRAIN FUNCTIONALITY", None,
                                             "create_train_functionality", scopes["dashboard_controller"][4])
    relay = [
        "getOutput(side: string) -> boolean", "getInput(side: string) -> boolean",
        "getAnalogOutput(side: string) -> integer", "getAnalogInput(side: string) -> integer",
        "getBundledOutput(side: string) -> integer", "getBundledInput(side: string) -> integer",
        "testBundledInput(side: string, mask: integer) -> boolean",
        "setOutput(side: string, value: boolean) -> void [unavailable]",
        "setAnalogOutput(side: string, value: integer) -> void [unavailable]",
        "setBundledOutput(side: string, value: integer) -> void [unavailable]",
    ]
    assert source_methods("contraption/VirtualCcPeripheralAdapter.kt", "MobileRedstoneRelayPeripheral") == {
        SIGNATURE.fullmatch(s)[1] for s in relay
    }
    scopes["mobile_redstone_relay"] = ("Redstone Relay handle", "EMBEDDED · MOVING CONTRAPTION", None, None, relay)
    mobile = source_methods("computer/MobilePeripheralLuaApi.kt", "MobilePeripheralLuaApi")
    modules = scopes["peripherals"][4]
    mobile_signatures = [s for s in modules if SIGNATURE.fullmatch(s)[1] in mobile]
    assert set(SIGNATURE.fullmatch(s)[1] for s in mobile_signatures) == mobile
    scopes["mobile_peripherals"] = ("peripherals (moving)", "EMBEDDED · MOVING CONTRAPTION", "cc_aeroworks.peripherals", None, mobile_signatures)
    mobile_telemetry = scopes["telemetry"][4]
    assert set(SIGNATURE.fullmatch(s)[1] for s in mobile_telemetry) == source_methods("computer/MobileTelemetryLuaApi.kt", "MobileTelemetryLuaApi")
    scopes["mobile_telemetry"] = ("telemetry (moving)", "EMBEDDED · MOVING CONTRAPTION", "cc_aeroworks.mobile_telemetry", None,
                                  [s.replace(" -> table", " -> void [unavailable]") if s.startswith(("rename", "clear"))
                                   else s.replace(" -> DockHandle|nil", " -> nil").replace(" -> table<string,DockHandle>", " -> table")
                                   for s in mobile_telemetry])
    scopes["external_desk_handle"] = ("ControlDesk handle", "EXTERNAL CC:TWEAKED", None, None, scopes["control_desk"][4] + [
        s + " [create_radar]" for s in scopes["radar_control_desk"][4]
    ])
    scopes["peripheral_handle"] = ("Peripheral handle", "EMBEDDED · DISCOVERED DEVICE", None, None, [
        "getPeripheralInfo() -> table",
    ])
    scopes["wired_network"] = ("wired_network", "EMBEDDED · MOVING CONTRAPTION · NETWORK CARRIER", None, None, [])
    for scope in ("display", "touchdisplay"):
        path = checker.DISPLAY_MODULE if scope == "display" else checker.TOUCH_MODULE
        exported = set(re.findall(rf"function {scope}\.([\w]+)\(", path.read_text()))
        assert exported <= {SIGNATURE.fullmatch(s)[1] for s in scopes[scope][4]}, scope
    factories = (KOTLIN / "computer/ComputerConsoleAccess.kt").read_text()
    assert set(re.findall(r"\b([\w]+LuaApi)(?:\(|\))", factories)) == {
        "ComputerConsoleLuaApi", "MobilePeripheralLuaApi", "MobileTelemetryLuaApi", "TelemetryLuaApi",
        "ComputerControlLuaApi", "ComputerWireLuaApi", "ComputerWireAdminLuaApi", "ComputerChannelLuaApi",
        "ComputerChannelAdminLuaApi", "DisplayScriptDiagnosticsLuaApi",
    }
    names = set(re.findall(r'const val \w+_EVENT: String = "cc_aeroworks_(\w+)"', (KOTLIN / "CCAeroworks.kt").read_text()))
    assert names == EVENTS.keys() | {"multiblock_input", "multiblock_changed"}
    handler_source = checker.HANDLERS.read_text()
    assert all(f"handler.{name}" in handler_source for name in CALLBACKS)

    contexts, entries = [], []
    for scope, (label, availability, module, required, signatures) in scopes.items():
        receiver = "module" if module else "handle" if scope in HANDLES else "peripheral"
        alias = "telemetry" if scope == "mobile_telemetry" else module.rsplit(".", 1)[-1] if module and module.startswith("cc_aeroworks.") else None
        context = dict(id=scope, name=label, availability=availability.replace(r'\"', '"'), receiver=receiver,
                       api=module or PERIPHERALS.get(scope) or HANDLES.get(scope) or scope)
        if alias:
            context["global"] = alias
        contexts.append(context)
        seen = collections.Counter()
        for signature in signatures:
            name, args, results, tag = SIGNATURE.fullmatch(signature).groups()
            seen[name] += 1
            id_suffix = f".{seen[name]}" if seen[name] > 1 else ""
            returns = ([field(value) for value in split_types(results[1:-1])] if results.startswith("(")
                       else [] if results == "void" else [{"name": "result", "type": results}])
            if scope == "peripherals" and name == "getDesks":
                returns[0]["type"] = "table<string,DeskHandle>"
            if scope in {"display", "touchdisplay"} and name == "resolve":
                returns[0]["type"] = "DeskHandle|ControlDesk|nil"
            addon = required or {"CC: Terminals": "ccterminals", "create_radar": "create_radar"}.get(tag)
            if scope in {"wires", "channels"} and name in {"set", "pulse", "reset", "resetAll", "setWire", "pulseWire", "resetWire"}:
                addon = "drivebywire"
            entry = dict(id=f"{scope}.{name}{id_suffix}", context=scope, method=name,
                         arguments=[field(value) for value in split_types(args)], returns=returns, effect=not bool(READ.match(name)) or not returns)
            if addon:
                entry["mod"] = addon
            if addon == "create_radar":
                entry["availability"] = "Create: Radars 0.4.9.4 or a compatible 5.1.1 monitor API"
            if tag == "unavailable":
                entry["availability"] = "This operation reports that it is unavailable on a moving contraption"
            if tag == "legacy":
                entry["legacy"] = True
            entries.append(entry)

    # Standard CC discovery is needed to connect the external typed handle in a graph.
    contexts.append(dict(id="discovery", name="ControlDesk discovery", availability="EXTERNAL CC:TWEAKED", receiver="global", api="peripheral"))
    entries.append(dict(id="discovery.findControlDesk", context="discovery", method="find", arguments=[
        dict(name="type", type="string", default=DESK)
    ], returns=[dict(name="desk", type="ControlDesk|nil")], effect=False))
    events = [dict(id="cc_aeroworks_" + name, returns=[field(value) for value in payload.split()]) for name, payload in EVENTS.items()]
    return dict(schema=2, mod="cc_aeroworks", version="1.6.0", contexts=contexts, functions=entries, events=events, displayHandlers=CALLBACKS)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--write", action="store_true", help="Regenerate the resource after an intentional Lua API change")
    output = json.dumps(make_catalog(), ensure_ascii=False, indent=2) + "\n"
    if cli.parse_args().write:
        TARGET.write_text(output)
    else:
        assert TARGET.read_text() == output, "Lua catalog is stale. Run tools/graphstudio-api.py --write"
    print("GraphStudio Lua API catalog verified")
