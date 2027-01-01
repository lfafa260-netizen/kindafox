# Sample game — 2048 (Firefox OS packaged app)

`sample-2048-firefoxos.zip` is a packaged Firefox OS app built from the
open-source port of 2048 for Firefox OS:

- Source: https://github.com/soapdog/2048 (Andre Alves Garzia)
- Original game: 2048 by Gabriele Cirulli
- License: MIT (see `LICENSE.txt` inside the zip)

It follows the documented packaged-app structure: `manifest.webapp` at the
zip root, `launch_path` `/index.html`, icons under `img/logo-*.png`.

Use it to verify KindaFox end-to-end (in CI it is also attached to every
GitHub Release): install the KindaFox APK, open it, tap **Import ZIP**, pick
this file — the 2048 icon should appear in the library and the game should
launch (portrait, swipe or arrow keys/WASD).
