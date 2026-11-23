"""Hand clearance and coplanar-surface repair shared by the asset generator."""
import copy
import json
from pathlib import Path

DEVICES = {'forge_box', 'aegis_legend', 'drag_s', 'aura_disposable', 'nova_disposable',
           'breeze_disposable', 'pulse_disposable', 'neon_disposable', 'orbit_pod',
           'xros_5_mini', 'xros_4', 'caliburn_g3', 'argus_g2'}

def finish(name, model):
    if not (name.startswith('pafos_') or name in DEVICES):
        return model
    display = model['display']
    # Move the body toward the fingers, away from the middle of the palm.
    display['thirdperson_righthand']['translation'] = [0, 1, -1.5]
    for view in ('firstperson', 'thirdperson'):
        right = display[view + '_righthand']
        left = copy.deepcopy(right)
        # Vanilla mirrors X translation and Y/Z rotation for the left arm.
        display[view + '_lefthand'] = left
    # Overlapping trim boxes must not share an outward-facing plane with
    # the shell: move the trim plane by a subpixel amount to prevent flicker.
    previous = []
    for box in model['elements']:
        for other in previous:
            for axis in range(3):
                if not all(min(box['to'][k], other['to'][k]) - max(box['from'][k], other['from'][k]) > 1e-6
                           for k in range(3) if k != axis):
                    continue
                for edge, sign in [('from', -1), ('to', 1)]:
                    if abs(box[edge][axis] - other[edge][axis]) < 1e-6:
                        box[edge][axis] = round(box[edge][axis] + sign * .01, 5)
        previous.append(box)
    return model

if __name__ == '__main__':
    root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/vaporworks/models/item'
    count = 0
    for path in root.glob('*.json'):
        if path.stem.startswith('pafos_') or path.stem in DEVICES:
            model = finish(path.stem, json.loads(path.read_text()))
            path.write_text(json.dumps(model, ensure_ascii=False, indent=2) + '\n')
            count += 1
    print(f'Updated {count} vape models')
