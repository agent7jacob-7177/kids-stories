# Option B: render notes (task 1963, 2026-12-22)

- **Model:** FLUX.2 [klein] 4B (distilled), Apache-2.0, `Comfy-Org/flux2-klein-4B` revision 5b3abca; text encoder `qwen_3_4b_fp4_flux2`; `flux2-vae`. Licence text read from `black-forest-labs/FLUX.2-klein-4B` revision e7b7dc2.
- **Tool:** ComfyUI on a 16 GB GPU, which was enough. 4 steps, euler, Flux2Scheduler, no negative prompt (the distilled model does not use one).
- **Time:** 5 to 8 seconds per picture; 20 pictures in about 2 minutes.
- **Poses:** sleepy and worried were made by editing the happy picture of the same seed (reference latent), not from text alone.
- **Tries:** Pip seeds 11-14 (14 used), pond seeds 21-24 (21 used), Fern seeds 31-32 (32 used), whole page 41-42 (not used).
- **Clean-up:** script only: background removed, one even white paper edge added, a soft shadow on the page. No hand edits, so read the copyright note on the page before relying on this art.
- **Files:** `b-pond-raw.png` and `b-pip-raw-strip.png` are straight from the model (reduced to a palette to save space). There is no separate cleaned pond because nothing was changed.
