"""Check release packaging invariants; moderation approval is a separate platform decision."""
import json
from pathlib import Path
import sys
import zipfile

for argument in sys.argv[1:]:
    path = Path(argument)
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        assert archive.testzip() is None, "Corrupted archive"
        assert "vaporworks-curseforge" in names, "Missing distribution marker"
        metadata = json.loads(archive.read("fabric.mod.json"))
        assert metadata["depends"]["minecraft"] == ">=26.3 <26.4", "Wrong target"
        forbidden = [name for name in names if
            name.lower().endswith((".jar", ".zip", ".exe", ".dll", ".so", ".dylib", ".bat", ".sh", ".ps1"))
            or name.startswith(("browser/", "doom/"))
            or "verification" in name.lower() or name.endswith("Test.class")]
        assert not forbidden, f"Unexpected executable/runtime/test files: {forbidden}"
        for bridge in ("PhoneBrowser", "PhoneDoom"):
            code = archive.read(f"com/createfly/vaporworks/client/{bridge}.class")
            assert b"ProcessBuilder" not in code and b"ServerSocket" not in code, bridge
        print(f"PASS {path.name}: Fabric 26.3, marker present, no extracted runtimes or test classes")
