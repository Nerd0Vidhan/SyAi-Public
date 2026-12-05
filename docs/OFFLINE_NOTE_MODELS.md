# Offline models in the note editor

Open the note editor’s sparkle tool. Summarize and Explain accept a short passage or use the current page’s text when the field is empty. Improve prompt rewrites an instruction. The input limit is 1,500 UTF-8 bytes, and output is capped at 192 tokens. These tools target short English passages.

## Packaging and execution

The app ships SmolLM2-135M-Instruct in Q4_K_M GGUF format and an ARM64 llama.cpp runtime. The two asset parts reconstruct one 105,454,432-byte model. First text inference needs that much additional free storage for the memory-mappable file in the app’s no-backup directory. Workers serialize inference and release native model memory after each request. Model size is a disk measurement. Peak working memory and latency depend on the device and input.

The first release uses bundled assets. For optional delivery, move the two GGUF parts into an on-demand asset pack, verify the reconstructed file against the SHA-256 in the model notice, and supply that file path to the same inference call. Keep the stroke codebook in the base app so named sketches and tracing can work independently of the text download.

[Base model](https://huggingface.co/HuggingFaceTB/SmolLM2-135M-Instruct) · [Quantization](https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF) · [Android runtime](https://github.com/ffmpegkit-maintained/llama-android)

## Point drawings

Offline sketch supports 25 subjects and places up to four distinct subjects side by side. For example, “a red cat and a blue dog” produces two sets of colored strokes in one editable drawing. Named subjects resolve directly. Other prompts ask the text model to select a subject from the catalogue. The model can approximate an unfamiliar subject with a familiar one.

The training script samples 256 recognized drawings per subject, clusters them by ink occupancy, and saves a representative stroke sequence for each of five clusters. Prompt-dependent selection preserves the original pen lifts. Run `python tools/train_sketches.py` from the repository root with NumPy installed to rebuild the codebook.

Trace drawing accepts a user-selected image, scales it down to at most 320 pixels on the longest side, removes near-white paper and transparent pixels, and joins color-region boundaries into editable contours. This works best on flat-color line art. Both routes scale coordinates into page points. Raster image generation is reserved for a future release.

[Quick, Draw! training data](https://github.com/googlecreativelab/quickdraw-dataset)

Draw with Gemini handles open-ended scene composition using the configured API key. Its output is a set of independently colored SVG paths. The app samples curves into editable note points, preserving pen lifts. This option sends the drawing prompt to Google. Raster image generation remains marked Coming soon.

## Jobs and notifications

WorkManager records the note ID, stable page ID and action. Its foreground service reports waiting, model preparation, inference or tracing, and completion or failure. Android notification permission controls drawer visibility. The same job status is available in Offline tools.

A notification opens the originating note and selects the action. Completed jobs offer **Add to original page** so results can be inserted after navigating away. Result IDs prevent duplicate insertion. WorkManager retains completed jobs for at least seven days. After WorkManager prunes an expired job, a subsequent worker removes its result file.
