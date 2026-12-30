# Pictures of drawings (task 1979)

Behind the gate and the consent page of `docs/PERSONAL_TOUCHES.md`, in the package `keepsakes`:

- `DrawingCamera` is the device's camera (CameraX on Android, AVFoundation on iOS). It is on exactly as long as `Live` is on screen and hands over one `Picture` in memory. `DrawingStudio` holds that photo and the cut-out; only `save` writes, and only the cut-out as a PNG without extra blocks.
- `DrawingCutOut` is our own code: it finds the sheet, evens out the light, keeps what differs from the paper and fills what the lines enclose. `tools/drawings/make_fixtures.py` makes the test pictures; the sheet below shows the results.
- Leaving, locking or Back drops everything. The manifest turns off Android's camera compatibility treatment on `<application>`: it would restart the activity on large screens, which counts as leaving.

![Each photo above its cut-out](cut-outs.jpg)
