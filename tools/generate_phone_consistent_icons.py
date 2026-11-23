"""Compatibility entry point: use vendored upstream icons, never custom glyphs."""
import runpy
from pathlib import Path
runpy.run_path(str(Path(__file__).with_name('import_phone_icon_packs.py')),run_name='__main__')
