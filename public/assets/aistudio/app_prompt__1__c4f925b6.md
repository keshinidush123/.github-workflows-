# Prompt for building the Screen Recorder + Video Compressor app

This file has the same prompt twice: English first (recommended to paste, coding AIs follow it best), then Gujarati.

---

## 1. English prompt

# Prompt: Screen Recorder + Video Compressor app

Copy everything inside the block below and paste it into your AI coding tool (Claude, ChatGPT, Cursor, etc.).
It is written for a Windows desktop app. If you want an Android app instead, change the "Platform" line and say so.

---

Build me a single desktop application that does two things: **record the screen** (with quality options from 240p up to the original resolution) and **compress large videos down to a chosen size (1–50 MB)** — and it must also be able to keep the video looking like the original while saving it in a much smaller file.

## Platform and stack
- Windows 10/11 is the main target. Use Python 3.10+ with a tkinter GUI (ttk widgets) and call `ffmpeg` through `subprocess`. No other third-party libraries.
- Put everything in one file `video_tool.py` so it is easy to run. Add a small `README.md` with install and run steps.
- `ffmpeg` must be found automatically: first on PATH, then `ffmpeg.exe` next to the script. If it is missing, show a clear message with install steps instead of crashing. `ffprobe` may be missing — fall back to parsing `ffmpeg -i` output.
- Also support macOS (avfoundation) and Linux (x11grab + pulse) capture, and expose a `--display` / `--audio-device` option for them.
- Support file paths with spaces and Gujarati/Unicode characters.

## Feature 1 — Screen recorder
- Record the whole screen to MP4 (H.264 + AAC, `-pix_fmt yuv420p`, `-movflags +faststart`).
- **Quality must be selectable in the UI**, with these presets (include the small 240p and 360p options — they are the point of the recorder, for very small files):
  - 240p (smallest): 240p, 15 fps, CRF 32
  - 360p (very low): 360p, 15 fps, CRF 30
  - 480p (low): 480p, 15 fps, CRF 30
  - 720p (medium): 720p, 24 fps, CRF 26
  - 1080p (high): 1080p, 30 fps, CRF 22
  - Original: source resolution, 30 fps, CRF 20
- **"Small file, original look" option**: a checkbox "Record in small file size (same look as the screen)". When it is on, record as above and, after Stop, re-encode the recording once with libx265 (HEVC) at CRF 28, `-preset medium`, keeping the same resolution and fps (fall back to libx264 CRF 26 if libx265 is not in this ffmpeg build), then delete the raw temporary file and keep only the small one. Show before/after MB in the log.
- **"Compress after recording" option**: a checkbox plus a target-MB spinbox (1–50) on the recorder tab. When it is on, Stop → the recording is immediately run through the compressor's target-size path (Feature 2) and the final file is saved as `<name>_compressed.mp4`; the raw recording is deleted unless "keep original" is ticked. So one click gives a small, ready-to-share file.
- A separate FPS dropdown (15 / 24 / 30 / 60) and an "audio" checkbox (record the microphone / system sound; auto-detect the Windows dshow device name with `ffmpeg -list_devices true -f dshow -i dummy`).
- Never upscale: if the screen is smaller than the preset, keep the source size. Use a scale filter such as `scale=w='trunc(min(1,720/ih)*iw/2)*2':h='trunc(min(1,720/ih)*ih/2)*2'` (always even numbers).
- Use `-preset ultrafast` so recording keeps up in real time.
- Buttons: Start, Stop, choose output folder, a running timer (mm:ss), and a log area.
- Stop must send `q` to ffmpeg's stdin (not kill), so the MP4 is finalised and playable.

## Feature 2 — Video compressor
- Accept any video the user picks (mp4, mkv, mov, avi, webm, m4v), including multi-GB files. Never load the video into memory — ffmpeg streams it.
- Three modes, chosen in the UI:
  1. **Target size (MB)** — the main feature. A spinbox from 1 to 50 MB (allow decimals like 2.5). The user should be able to hit any size from 1 MB to 50 MB.
  2. **Keep original quality, smallest size** — no downscaling: keep the source resolution and fps exactly, and encode with libx265 (HEVC) CRF 28, `-preset medium` (fall back to libx264 CRF 26 if libx265 is not available). Single pass. The result should look the same as the original but be roughly 1/4 to 1/2 of the size. Show before/after MB and the percentage saved.
  3. **Quality preset** — 240p / 360p / 480p / 720p / 1080p / Original (CRF 32 / 30 / 30 / 26 / 22 / 20 with the same resolution and fps caps as the recorder).
- Target-size maths (do this before encoding):
  - `total_kbps = target_MB * 1024 * 1024 * 8 * 0.95 / duration_seconds / 1000`
  - audio: 48 kbps when the budget is under 250 kbps, 64 under 500, 96 under 1000, else 128 (and 0 if the source has no audio)
  - `video_kbps = total_kbps - audio_kbps`
  - if `video_kbps < 40`, stop and show a clear error that says the smallest possible size for this video and suggests a number.
  - auto-downscale to fit the bitrate: video under 120 kbps → 240p, under 250 → 360p, under 500 → 480p, under 900 → 720p, under 2000 → 1080p, else keep the source size.
  - auto-fps cap: under 150 kbps → 15 fps, under 300 → 24 fps, else 30 fps (never above the source fps).
- Encode with **two-pass libx264**: pass 1 `-pass 1 -passlogfile <temp file> -an -f null NUL`, pass 2 the same video settings plus `-c:a aac -b:a <audio>k -movflags +faststart`. Use `-preset medium` by default, with a Speed selector (fast / medium / slow).
- After encoding, check the output size. If it is bigger than the target, re-encode once or twice with the video bitrate reduced proportionally. Report the final size in MB and the percentage saved.
- Default output name: `<input name>_compressed.mp4` next to the input, editable in the UI.
- Progress bar driven by parsing `time=HH:MM:SS.ms` from ffmpeg's stderr (pass 1 = 0–50 %, pass 2 = 50–100 %). Add a Cancel button that kills the ffmpeg process and deletes the partial output.

## UI
- One window, two tabs: **Record Screen** and **Compress Video**, title showing the version.
- All work runs in a background thread; the window never freezes. Use `root.after(...)` to update widgets from the thread.
- Every error dialog shows the real ffmpeg message (last lines of stderr), never an empty "failed" message.
- A log box on each tab so the user can copy the error text.
- A small version + build date line, and a `--version` flag that prints the same.

## Command line (same file)
- `python video_tool.py gui` — opens the window (also the default when run with no arguments)
- `python video_tool.py record --quality medium --fps 30 --audio --out recording.mp4`
- `python video_tool.py compress input.mp4 --size 25`
- `python video_tool.py compress input.mp4 --quality medium`
- `python video_tool.py info input.mp4` — prints duration, resolution, fps, audio yes/no, size

## Acceptance tests you must run and report
1. Make a 60-second 720p test video with ffmpeg, compress it with `--size 5` → the output file must be ≤ 5 MB and must play (check with `ffmpeg -v error -i out.mp4 -f null -`).
2. Compress a 10-minute video to 50 MB → output ≤ 50 MB, and the progress bar reaches 100 %.
3. Compress the 10-minute video to 1 MB → either it works (much lower resolution) or it shows the clear "minimum size is X MB" error. No crash.
4. Record 10 seconds at Medium quality with audio on → the file exists, plays, and has an audio stream.
5. Press Cancel in the middle of a compression → no leftover partial file.
6. A path with spaces and a Gujarati file name works in both features.
7. Record 10 seconds at 240p and again at 360p → both files exist, play, and are clearly smaller than a 720p recording of the same length.
8. Compress a video with "Keep original quality, smallest size" → the output has the same width, height and fps as the input and is at least 40 % smaller.
9. Record 10 seconds with "Compress after recording → 5 MB" ticked → only the compressed file is left, it is ≤ 5 MB and it plays.

Finish with a short list of what you built, how to run it, and what you could not test.


---

# Prompt (ગુજરાતી) — Screen Recorder + Video Compressor app

નીચેનું આખું ભાગ કૉપિ કરીને તમારા AI કોડિંગ ટૂલમાં પેસ્ટ કરો.

---

એક સિંગલ ડેસ્કટોપ એપ્લિકેશન બનાવો જે બે વસ્તુઓ કરે: સ્ક્રીન રેકોર્ડ કરે (240p થી લઈને મૂળ રિઝોલ્યુશન સુધીના ગુણવત્તા વિકલ્પો સાથે) અને મોટી વિડિયોઝને પસંદ કરેલા કદ (1–50 MB) સુધી કમ્પ્રેસ કરે — અને તેણે વિડિયોને મૂળ જેવો જ દેખાડતી વખતે તેને ઘણી નાની ફાઇલમાં સેવ કરવામાં પણ સક્ષમ હોવું જોઈએ.

પ્લેટફોર્મ અને સ્ટેક:
- Windows 10/11 મુખ્ય લક્ષ્ય છે. tkinter GUI (ttk widgets) સાથે Python 3.10+ નો ઉપયોગ કરો અને subprocess દ્વારા ffmpeg ને કૉલ કરો. અન્ય કોઈ થર્ડ-પાર્ટી લાઇબ્રેરીઓ નહીં.
- બધું એક જ ફાઇલ video_tool.py માં મૂકો જેથી તેને ચલાવવું સરળ બને. ઇન્સ્ટોલ અને રન સ્ટેપ્સ સાથે એક નાનું README.md ઉમેરો.
- ffmpeg આપમેળે મળવું જોઈએ: પહેલા PATH પર, પછી સ્ક્રિપ્ટની બાજુમાં ffmpeg.exe. જો તે ન મળે, તો ક્રેશ થવાને બદલે ઇન્સ્ટોલ સ્ટેપ્સ સાથે સ્પષ્ટ મેસેજ બતાવો. ffprobe ન પણ મળે — તો ffmpeg -i આઉટપુટ પાર્સ કરવા પર પાછા ફરો.
- macOS (avfoundation) અને Linux (x11grab + pulse) કેપ્ચરને પણ સપોર્ટ કરો, અને તેમના માટે --display / --audio-device વિકલ્પ આપો.
- સ્પેસ અને ગુજરાતી/યુનિકોડ અક્ષરોવાળા ફાઇલ પાથને સપોર્ટ કરો.

ફીચર 1 — સ્ક્રીન રેકોર્ડર:
- આખી સ્ક્રીનને MP4 માં રેકોર્ડ કરો (H.264 + AAC, -pix_fmt yuv420p, -movflags +faststart).
- UI માં ગુણવત્તા પસંદ કરી શકાય તેવી હોવી જોઈએ, આ પ્રીસેટ્સ સાથે (નાના 240p અને 360p વિકલ્પો શામેલ કરો — તે રેકોર્ડરના મુખ્ય હેતુ છે, ખૂબ નાની ફાઇલો માટે): 240p (સૌથી નાનું): 240p, 15 fps, CRF 32. 360p (ખૂબ ઓછી): 360p, 15 fps, CRF 30. 480p (ઓછી): 480p, 15 fps, CRF 30. 720p (મધ્યમ): 720p, 24 fps, CRF 26. 1080p (ઉચ્ચ): 1080p, 30 fps, CRF 22. મૂળ (Original): સોર્સ રિઝોલ્યુશન, 30 fps, CRF 20.
- "નાની ફાઇલ, મૂળ દેખાવ" વિકલ્પ: એક ચેકબોક્સ "નાની ફાઇલ સાઇઝમાં રેકોર્ડ કરો (સ્ક્રીન જેવો જ દેખાવ)". જ્યારે તે ચાલુ હોય, ત્યારે ઉપર મુજબ રેકોર્ડ કરો અને, સ્ટોપ કર્યા પછી, રેકોર્ડિંગને એકવાર libx265 (HEVC) સાથે CRF 28, -preset medium પર ફરીથી એન્કોડ કરો, સમાન રિઝોલ્યુશન અને fps રાખો (જો આ ffmpeg બિલ્ડમાં libx265 ન હોય તો libx264 CRF 26 પર પાછા ફરો), પછી કાચી કામચલાઉ ફાઇલ કાઢી નાખો અને માત્ર નાની ફાઇલ રાખો. લોગમાં પહેલા/પછીના MB બતાવો.
- "રેકોર્ડિંગ પછી કમ્પ્રેસ કરો" વિકલ્પ: રેકોર્ડર ટેબ પર એક ચેકબોક્સ અને ટાર્ગેટ-MB સ્પિનબોક્સ (1–50). જ્યારે તે ચાલુ હોય, ત્યારે સ્ટોપ → રેકોર્ડિંગ તરત જ કમ્પ્રેસરના ટાર્ગેટ-સાઇઝ પાથ (ફીચર 2) દ્વારા ચલાવવામાં આવે છે અને અંતિમ ફાઇલ <name>_compressed.mp4 તરીકે સેવ થાય છે; કાચું રેકોર્ડિંગ કાઢી નાખવામાં આવે છે સિવાય કે "મૂળ રાખો" પર ટિક કરેલ હોય. તેથી એક ક્લિકથી નાની, શેર કરવા માટે તૈયાર ફાઇલ મળે છે.
- એક અલગ FPS ડ્રોપડાઉન (15 / 24 / 30 / 60) અને એક "ઓડિયો" ચેકબોક્સ (માઇક્રોફોન / સિસ્ટમ અવાજ રેકોર્ડ કરો; ffmpeg -list_devices true -f dshow -i dummy સાથે Windows dshow ડિવાઇસનું નામ આપમેળે શોધો).
- ક્યારેય અપસ્કેલ નહીં: જો સ્ક્રીન પ્રીસેટ કરતા નાની હોય, તો સોર્સ સાઇઝ રાખો. scale=w='trunc(min(1,720/ih)*iw/2)*2':h='trunc(min(1,720/ih)*ih/2)*2' જેવા સ્કેલ ફિલ્ટરનો ઉપયોગ કરો (હંમેશા બેકી સંખ્યાઓ).
- -preset ultrafast નો ઉપયોગ કરો જેથી રેકોર્ડિંગ વાસ્તવિક સમયમાં ચાલુ રહે.
- બટનો: સ્ટાર્ટ, સ્ટોપ, આઉટપુટ ફોલ્ડર પસંદ કરો, ચાલતો ટાઇમર (mm:ss), અને એક લોગ એરિયા.
- સ્ટોપ એ ffmpeg ના stdin પર q મોકલવું જોઈએ (કિલ નહીં), જેથી MP4 અંતિમ બને અને વગાડી શકાય.

ફીચર 2 — વિડિયો કમ્પ્રેસર:
- યુઝર પસંદ કરે તેવો કોઈપણ વિડિયો સ્વીકારો (mp4, mkv, mov, avi, webm, m4v), જેમાં મલ્ટી-GB ફાઇલો શામેલ છે. વિડિયોને ક્યારેય મેમરીમાં લોડ ન કરો — ffmpeg તેને સ્ટ્રીમ કરે છે.
- ત્રણ મોડ્સ, જે UI માં પસંદ કરવાના છે: 1) ટાર્ગેટ સાઇઝ (MB) — મુખ્ય ફીચર. 1 થી 50 MB સુધીનું સ્પિનબોક્સ (2.5 જેવા દશાંશની મંજૂરી આપો). યુઝર 1 MB થી 50 MB સુધીનું કોઈપણ કદ પસંદ કરી શકવો જોઈએ. 2) મૂળ ગુણવત્તા રાખો, સૌથી નાની સાઇઝ — ડાઉનસ્કેલિંગ નહીં: સોર્સ રિઝોલ્યુશન અને fps બરાબર રાખો, અને libx265 (HEVC) CRF 28, -preset medium સાથે એન્કોડ કરો (જો libx265 ઉપલબ્ધ ન હોય તો libx264 CRF 26 પર પાછા ફરો). સિંગલ પાસ. પરિણામ મૂળ જેવું જ દેખાવું જોઈએ પરંતુ કદમાં આશરે 1/4 થી 1/2 હોવું જોઈએ. પહેલા/પછીના MB અને બચાવેલ ટકાવારી બતાવો. 3) ગુણવત્તા પ્રીસેટ — 240p / 360p / 480p / 720p / 1080p / મૂળ (મૂળ રિઝોલ્યુશન અને fps કેપ્સ સાથે રેકોર્ડર જેવા જ CRF 32 / 30 / 30 / 26 / 22 / 20).
- ટાર્ગેટ-સાઇઝ ગણિત (આ એન્કોડિંગ પહેલાં કરો): total_kbps = target_MB * 1024 * 1024 * 8 * 0.95 / duration_seconds / 1000. ઓડિયો: 48 kbps જ્યારે બજેટ 250 kbps થી ઓછું હોય, 64 જ્યારે 500 થી ઓછું હોય, 96 જ્યારે 1000 થી ઓછું હોય, બાકી 128 (અને જો સોર્સમાં કોઈ ઓડિયો ન હોય તો 0). video_kbps = total_kbps - audio_kbps. જો video_kbps < 40, તો અટકો અને એક સ્પષ્ટ ભૂલ બતાવો જે કહે છે કે આ વિડિયો માટે શક્ય સૌથી નાની સાઇઝ અને એક નંબર સૂચવે છે. બિટરેટને ફિટ કરવા માટે ઓટો-ડાઉનસ્કેલ: વિડિયો 120 kbps થી ઓછો → 240p, 250 થી ઓછો → 360p, 500 થી ઓછો → 480p, 900 થી ઓછો → 720p, 2000 થી ઓછો → 1080p, બાકી સોર્સ સાઇઝ રાખો. ઓટો-fps કેપ: 150 kbps થી ઓછો → 15 fps, 300 થી ઓછો → 24 fps, બાકી 30 fps (ક્યારેય સોર્સ fps થી ઉપર નહીં).
- ટુ-પાસ libx264 સાથે એન્કોડ કરો: પાસ 1 -pass 1 -passlogfile <temp file> -an -f null NUL, પાસ 2 સમાન વિડિયો સેટિંગ્સ વત્તા -c:a aac -b:a <audio>k -movflags +faststart. ડિફોલ્ટ રૂપે -preset medium નો ઉપયોગ કરો, સ્પીડ સિલેક્ટર (ફાસ્ટ / મીડિયમ / સ્લો) સાથે.
- એન્કોડિંગ પછી, આઉટપુટ સાઇઝ તપાસો. જો તે ટાર્ગેટ કરતા મોટી હોય, તો વિડિયો બિટરેટ પ્રમાણસર ઘટાડીને એકવાર અથવા બે વાર ફરીથી એન્કોડ કરો. MB માં અંતિમ સાઇઝ અને બચાવેલ ટકાવારી રિપોર્ટ કરો.
- ડિફોલ્ટ આઉટપુટ નામ: ઇનપુટની બાજુમાં <input name>_compressed.mp4, જે UI માં એડિટ કરી શકાય તેવું છે.
- પ્રોગ્રેસ બાર ffmpeg ના stderr માંથી time=HH:MM:SS.ms પાર્સ કરીને ચલાવો (પાસ 1 = 0–50 %, પાસ 2 = 50–100 %). એક કેન્સલ બટન ઉમેરો જે ffmpeg પ્રક્રિયાને મારી નાખે અને આંશિક આઉટપુટ કાઢી નાખે.

UI:
- એક વિન્ડો, બે ટેબ: રેકોર્ડ સ્ક્રીન અને કમ્પ્રેસ વિડિયો, ટાઇટલ વર્ઝન બતાવે છે.
- બધું કામ બેકગ્રાઉન્ડ થ્રેડમાં ચાલે છે; વિન્ડો ક્યારેય ફ્રીઝ થતી નથી. થ્રેડમાંથી વિજેટ્સ અપડેટ કરવા માટે root.after(...) નો ઉપયોગ કરો.
- દરેક ભૂલ ડાયલોગ વાસ્તવિક ffmpeg મેસેજ (stderr ની છેલ્લી લાઇનો) બતાવે છે, ક્યારેય ખાલી "નિષ્ફળ" મેસેજ નહીં.
- દરેક ટેબ પર એક લોગ બોક્સ જેથી યુઝર ભૂલ ટેક્સ્ટ કોપી કરી શકે.
- એક નાની વર્ઝન + બિલ્ડ તારીખ લાઇન, અને એક --version ફ્લેગ જે સમાન પ્રિન્ટ કરે છે.

કમાન્ડ લાઇન (સમાન ફાઇલ):
- python video_tool.py gui — વિન્ડો ખોલે છે (કોઈ દલીલો વિના ચલાવવામાં આવે ત્યારે ડિફોલ્ટ પણ)
- python video_tool.py record --quality medium --fps 30 --audio --out recording.mp4
- python video_tool.py compress input.mp4 --size 25
- python video_tool.py compress input.mp4 --quality medium
- python video_tool.py info input.mp4 — અવધિ, રિઝોલ્યુશન, fps, ઓડિયો હા/ના, કદ પ્રિન્ટ કરે છે

સ્વીકૃતિ પરીક્ષણો જે તમારે ચલાવવા અને રિપોર્ટ કરવા જ જોઈએ:
1. ffmpeg સાથે 60-સેકન્ડનો 720p ટેસ્ટ વિડિયો બનાવો, તેને --size 5 સાથે કમ્પ્રેસ કરો → આઉટપુટ ફાઇલ ≤ 5 MB હોવી જોઈએ અને વગાડી શકાય તેવી હોવી જોઈએ (ffmpeg -v error -i out.mp4 -f null - સાથે તપાસો).
2. 10-મિનિટના વિડિયોને 50 MB સુધી કમ્પ્રેસ કરો → આઉટપુટ ≤ 50 MB, અને પ્રોગ્રેસ બાર 100 % સુધી પહોંચે છે.
3. 10-મિનિટના વિડિયોને 1 MB સુધી કમ્પ્રેસ કરો → કાં તો તે કામ કરે છે (ઘણી ઓછી રિઝોલ્યુશન) અથવા તે સ્પષ્ટ "ન્યૂનતમ કદ X MB છે" ભૂલ બતાવે છે. કોઈ ક્રેશ નહીં.
4. ઓડિયો ચાલુ રાખીને મધ્યમ ગુણવત્તા પર 10 સેકન્ડ રેકોર્ડ કરો → ફાઇલ અસ્તિત્વમાં છે, વગાડી શકાય છે, અને તેમાં ઓડિયો સ્ટ્રીમ છે.
5. કમ્પ્રેશનની વચ્ચે કેન્સલ દબાવો → કોઈ બાકી આંશિક ફાઇલ નહીં.
6. સ્પેસવાળો પાથ અને ગુજરાતી ફાઇલ નામ બંને ફીચરમાં કામ કરે છે.
7. 240p પર 10 સેકન્ડ રેકોર્ડ કરો અને ફરીથી 360p પર → બંને ફાઇલો અસ્તિત્વમાં છે, વગાડી શકાય છે, અને સમાન લંબાઈના 720p રેકોર્ડિંગ કરતા સ્પષ્ટપણે નાની છે.
8. "મૂળ ગુણવત્તા રાખો, સૌથી નાની સાઇઝ" સાથે વિડિયો કમ્પ્રેસ કરો → આઉટપુટમાં ઇનપુટ જેવી જ પહોળાઈ, ઊંચાઈ અને fps છે અને તે ઓછામાં ઓછી 40 % નાની છે.
9. "રેકોર્ડિંગ પછી કમ્પ્રેસ કરો → 5 MB" ટિક કરેલ હોય ત્યારે 10 સેકન્ડ રેકોર્ડ કરો → માત્ર કમ્પ્રેસ્ડ ફાઇલ બાકી રહે છે, તે ≤ 5 MB છે અને વગાડી શકાય છે.

તમે શું બનાવ્યું, તેને કેવી રીતે ચલાવવું, અને તમે શું પરીક્ષણ કરી શક્યા નહીં તેની ટૂંકી સૂચિ સાથે સમાપ્ત કરો.
