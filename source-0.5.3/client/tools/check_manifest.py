"""Check a decoded WhiteMAX AndroidManifest.xml for the MaxYou preview."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
PACKAGE = "dev.g4ytt.maxyou.preview"
ORIGINALS = ("ru.oneme.app", "dev.g4ytt.maxyou")
COMPONENTS = {"activity", "activity-alias", "service", "receiver", "provider"}


def original(value, PACKAGE=PACKAGE):
    if value == PACKAGE or value.startswith(PACKAGE + "."):
        return False
    return any(value == p or value.startswith(p + ".") for p in ORIGINALS)


def check(root, smali, PACKAGE=PACKAGE):
    errors, warnings = [], []
    package = root.get("package", "")
    if root.tag != "manifest" or package != PACKAGE:
        errors.append(f"manifest package={package!r}, expected {PACKAGE}")
    app = root.find("application")
    if app is None:
        return errors + ["missing application"], warnings

    def attr(node, key="name"):
        return node.get(ANDROID + key, "").strip()

    def class_name(name):
        if name.startswith("."):
            return package + name
        return name if "." in name else package + "." + name

    declarations = set()
    for node in root.findall("permission"):
        name = attr(node)
        if not name or not name.startswith(PACKAGE + ".") or name in declarations:
            errors.append(f"permission: duplicate or outside preview namespace: {name!r}")
        declarations.add(name)
    for node in root.iter():
        keys = ["permission", "readPermission", "writePermission"]
        if node.tag.startswith("uses-permission"):
            keys.append("name")
        for key in keys:
            name = attr(node, key)
            if original(name, PACKAGE) or (name.startswith(PACKAGE + ".") and name not in declarations):
                errors.append(f"{node.tag} {attr(node)}: stale or undeclared {key}={name}")
        if node.tag == "meta-data" and attr(node) == "com.vk.push.pushsdk.process_name":
            if attr(node, "value") != PACKAGE:
                warnings.append(f"pushsdk.process_name={attr(node, 'value')}")
        if attr(node, "taskAffinity") == "one.me.application":
            warnings.append(f"{attr(node)}: shared taskAffinity=one.me.application")

    authorities = {}
    activities = {class_name(attr(n)) for n in app.findall("activity")}
    if attr(app) != "one.me.android.OneMeApplication":
        errors.append(f"application: unexpected class {attr(app)!r}")
    if "one.me.android.MainActivity" not in activities:
        errors.append("missing one.me.android.MainActivity")
    for node in [app, *(n for n in app if n.tag in COMPONENTS)]:
        name = attr(node)
        full = class_name(name)
        if not name or any(not part.replace("$", "_").isidentifier() for part in full.split(".")):
            errors.append(f"{node.tag}: invalid class {name!r}")
        elif node.tag == "activity-alias":
            target = attr(node, "targetActivity")
            if not target or class_name(target) not in activities:
                errors.append(f"{full}: missing targetActivity={target!r}")
        elif smali and not full.startswith("android."):
            path = full.replace(".", "/") + ".smali"
            if not any((folder / path).is_file() for folder in smali):
                errors.append(f"{node.tag}: class not found: {full}")
        elif original(full) or name.startswith(".") or "." not in name:
            warnings.append(f"{node.tag}: verify class {full} in DEX")
        if node.tag == "provider":
            for value in attr(node, "authorities").split(";"):
                key = value.strip()
                if not key.startswith(PACKAGE + ".") or key != value:
                    errors.append(f"provider {full}: invalid or non-preview authority={value!r}")
                if key in authorities:
                    errors.append(f"duplicate authority {key!r}: {authorities[key]} and {full}")
                authorities[key] = full
    return errors, warnings


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path, help="decoded text XML")
    args = parser.parse_args()
    try:
        manifest = ET.parse(args.manifest).getroot()
        folders = [p for p in args.manifest.parent.glob("smali*") if p.is_dir()]
        errors, warnings = check(manifest, folders)
    except (OSError, ET.ParseError) as exc:
        parser.error(str(exc))
    for error in errors:
        print("ERROR", error)
    for warning in warnings:
        print("WARN", warning)
    print(f"{len(errors)} error(s), {len(warnings)} warning(s), {len(folders)} smali folder(s)")
    raise SystemExit(1 if errors else 0)
