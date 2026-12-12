# GreenGemCut User Guide

> *Deutsch:* [Benutzeranleitung](../benutzeranleitung.md)

This guide is for gemstone cutters who want to use GreenGemCut. You do not need any programming knowledge. All technical terms are explained where they appear; the exact language description is in the [Greencode specification](../spec/greencode-0.1.md) (German).

## 1. What GreenGemCut can do

- You write a cut as a short text file (**Greencode**, extension `.grcode`) – or the **Cut Wizard** creates the skeleton for you.
- GreenGemCut **checks** the script: syntax, angles, indexes, meetpoints, material, critical angles – with plain-text messages and line numbers.
- You see the finished stone in a **tool window** – as a facet drawing or **realistic** with refraction, reflection, color and fire.
- You get **cutting instructions** as a table: facet by facet in cutting order, with angle, index and cut rule – to print out and take to the machine.
- From **phone photos of a rough stone**, GreenGemCut computes the stone's 3D model and suggests matching cuts.
- Everything runs locally on your computer; the HTML output opens in the browser and **loads nothing from the internet**.

Note: the rough stone function has not been tested with real stones yet. Always measure dimensions and position on the dop yourself before cutting.

## 2. Installing and starting

- **Linux (e.g. Linux Mint):** install the `.deb` package (double-click or `sudo dpkg -i …`), then start GreenGemCut from the start menu. `.grcode` files open directly in the GreenGemCut IDE.
- **Windows:** run the `.exe` installer and follow the instructions.
- **From source** (for the brave, as long as there are no finished packages): `./gradlew :intellij-plugin:runIde` starts IntelliJ IDEA with the plugin. Building the standalone IDE is described in [`ide/README.md`](../../ide/README.md) (German).

## 3. First stone in 10 minutes

1. Create a new project (*File › New Project …*).
2. Start *File › Cut Wizard …*. In new projects the wizard also greets you on its own (tool window **Cut Wizard** on the left).
3. Follow the wizard: name of the stone, material, variety, color (optional), clarity, desired cut. For the rough stone you can choose: **With photos on the scan sheet** (more precise, recommended) or **Measurements only**. On the photo path you first print the scan sheet (original size, 100 %), photograph stone and dop on it (20–40 photos; the wizard checks each photo immediately whether the sheet was recognized), load the photos in the wizard – or receive them directly from the phone via QR code in the same Wi-Fi network – and then click **Compute**: the wizard computes the rough stone's 3D model and takes over measurements and model. **Next** goes one step further, **Create Greencode** writes the skeleton into a new `.grcode` file. Details: [Guide: photographing the rough stone](photographing-rough-stones.md).
4. Open the file in the editor: on the right the tool window **Gem** appears with the 3D model.
5. Change an angle in the editor, e.g. `P1 angle 43.0` to `P1 angle 45.0`. The tool window recomputes immediately – the stone changes its shape.

## 4. Greencode in brief

This is what a complete stone looks like – reference cut 1 (simple round cut, [`referenzschliffe/01-einfacher-rundschliff.grcode`](../spec/referenzschliffe/01-einfacher-rundschliff.grcode), file in German):

```text
greencode 0.1

stone "Einfacher Rundschliff" {
    material  quartz
    gear      96
    symmetry  8 mirror
    outline   round 10 mm
    girdle    0.2 mm

    pavilion {
        G1  angle 90.0  index 96  girdle      // girdle: octagon
        P1  angle 43.0  index 96  center      // pavilion to the point
    }

    crown {
        C1  angle 37.0  index 96  girdle      // crown to the girdle
        T   table ratio 55 %                  // table: 55 % of the width
    }
}
```

The properties at a glance:

| Property | Meaning | Example |
|---|---|---|
| `material` | Material of the stone (or variety like `amethyst`) | `material quartz` |
| `color` | Color, optional: hue with tone or color code | `color violet dark`, `color "#7C42B8"` |
| `gear` | Index gear: number of divisions | `gear 96` |
| `symmetry` | Symmetry, optionally with `mirror` | `symmetry 8 mirror` |
| `outline` | Outline and size in mm: `round`, `oval`, `rectangle`, `square`, `marquise` (navette), `pear` (tip points to index 0) | `outline round 10 mm`, `outline marquise 14 x 7 mm`, `outline pear 12 x 8 mm` |
| `girdle` | Girdle thickness in mm or % of the width (default 2 %) | `girdle 0.2 mm` |
| `designer` | Who designed the cut (at most once) | `designer "Alex Schmitt"` |
| `date` | Date of the design as `YYYY`, `YYYY-MM` or `YYYY-MM-DD` | `date "2026-12-12"` |
| `notes` | Note about the design, may appear several times (each line its own paragraph in the cutting instructions) | `notes "For small stones under 6 mm."` |
| Tier | `<name> angle <angle> index <i1>[, <i2>…] <cut rule>` or `<name> table ratio <p> %` | `P1 angle 43.0 index 96 center` |
| Cut rule | `center` (to the middle), `girdle` (to the girdle), `level <h> mm` (height above the girdle), `depth <d> mm` (distance to the stone center), `meet A, B` (meetpoint), `table ratio <p> %` (table) | `meet P1, G1` |
| `frosted` | optional at the end of the line: facet stays matte (not polished) | `G1 angle 90.0 index 96 girdle frosted` |
| `preform` | optional at the end of the line (with `frosted` in any order): preform – only provides meetpoints for later facets and is cut away completely; in the guide it gets its own section label "Preform", count 0 and a note under the table | `V1 angle 45.0 index 96 center preform` |

The lines in `pavilion { … }` and `crown { … }` are the **cutting order**. Details and all rules are in the [specification](../spec/greencode-0.1.md) (German).

## 5. The editor

- **Colors** show keywords, numbers, names and comments – adjustable under *Settings › Editor › Color Scheme › Greencode*.
- **Completion:** *Ctrl+Space* suggests matching keywords and names.
- **Quick documentation:** *Ctrl+Q* shows meaning and example for a keyword.
- **Jump to facet:** *Ctrl+Click* on a name in `meet` jumps to the tier.
- **Structure view:** shows the stone's facets as a tree.
- **Comments:** *Ctrl+/* inserts `//` or removes it.
- **Errors and warnings** appear red or yellow directly in the text and in the status bar; the code `GC-…` is shown – see section 12 for the most common messages. Clicking a message jumps to the place in the script.

## 6. The "Gem" tool window

- **Drag** rotates the stone, the **mouse wheel** zooms, **double-click** restores the perspective.
- **Views:** Crown, Side, Pavilion, Perspective (at the top of the tool window bar).
- **Realistic:** shows the stone roughly as it will look when cut – refraction, reflection, color and fire in the light of a photo lamp. While rotating, preview images appear continuously, then the sharp image. What the realistic view shows and what it does not is described in [ADR 0015](../adr/0015-realistische-ansicht-und-steinfarbe.md) (German).
- **Color:** "As in the script" or one of the colors to try out.
- **See-through** and **Edges** apply to the facet drawing.
- **Click on a facet:** shows its values (section, angle, finish, area, corners, group) and you can jump to the line in the script. A frosted facet additionally shows "Finish: frosted".
- Below that are the **measurements of the stone**: facet count, L × W × H, crown height, pavilion depth, girdle, table, volume, weight (with material), critical angle and color.

## 7. Rough stone from photos and cut suggestion

From 20–40 phone photos of the rough stone on the scan sheet, GreenGemCut makes a 3D model and searches for the best fitting cut. The exact guide for photographing is in [photographing-rough-stones.md](photographing-rough-stones.md). In the IDE:

- *Tools › Rough stone › Print scan sheet …* – print the sheet at original size (100 %) and re-measure the 150 mm line.
- *Tools › Rough stone › Rough stone from photos …* – choose the photo folder, enter name and measured line, **Compute**.
- *Tools › Rough stone › Suggest a cut for the rough stone …* – choose the rough stone, material and cuts, **Search**; save and open the recommended cut.
- **Directly from the phone:** in the Cut Wizard on the **Photos** page, click **Connect phone** – scan the QR code with the phone or enter the displayed address in the phone's browser (same Wi-Fi network). The photos land immediately in the stone folder and are checked, without USB cable or cloud.

**Not yet tested with real stones:** always measure dimensions and position on the dop yourself before cutting.

## 8. Importing GemCad designs

If a cut design from the **GemCad** software is available as an `.asc` file, GreenGemCut converts it to Greencode:

- **In the IDE:** *File › Import GemCad design (.asc) …* or right-click the `.asc` file in the project view. After choosing the file, a small dialog asks for the **target width** (default 10 mm). GreenGemCut writes `name.grcode` next to the `.asc` file – if it already exists, it asks before overwriting – and opens the new file in the editor. The conversion report appears as a notification, errors as an error message.
- **On the command line:** `greencode import design.asc [--out <directory>] [--width <mm>] [--force]`. Without `--force`, an existing `.grcode` file is not overwritten.

**What is imported:** the facet planes with angle and index positions (with symmetry, one index per orbit), the symmetry (`y`) if every plane consists of whole orbits, the number of teeth (`g`), the stone name (first `H` line; further `H` and `F` lines as `notes`), the material from the refractive index (`I`) if exactly one material matches (otherwise a comment with the candidates), `G` instructions as a comment on the facet, and preforms: planes that are cut away completely later get `preform`.

**Why the facets are `depth`:** GemCad describes each plane by its distance from the center, not by a meetpoint. The conversion scales these distances to the target width, measures them from the bottom edge of the girdle (height 0 in Greencode) and writes them as `depth`. The stone is cut exactly as in GemCad; the meetpoints follow from that. As a check, GreenGemCut compiles the result and compares volume and facet counts with the GemCad design; any difference is listed in the report.

**What is dropped:** the culet (0° in the pavilion) – Greencode 0.1 has no 0° facets other than the table. The reference angle of the index gear in the `g` line is not imported; in Greencode index 0 always points along the length (x). Planes with a fractional index are dropped as well. Each of these gets a note in the report.

**Format source:** the `.asc` format is publicly documented (GemCad manual 2002, p. 21). GreenGemCut imports only via openly documented formats – see the [project plan, section 1.2](../projektplan.md) (German). GemCad is a separate program by another maker; GreenGemCut is not affiliated with it and uses the name only to identify the file format.

**Rights in other people's designs:** GreenGemCut only reads the file format and ships no third-party designs. Cut designs by other designers may be protected by copyright, registered as designs or patented. Cutting for private, non-commercial purposes is generally outside these rights. If you cut a third-party design commercially or pass on the converted file, follow the designer's terms. That is why the header and footer lines of the `.asc` file, which often name the designer and the copyright, are kept as `notes` and appear on the cutting instructions. You can also name the designer with `designer`.

**Files from elsewhere:** the conversion only accepts index gears with 2 to 1000 teeth and at most 2000 facets. Real designs stay far below that; the limit protects the IDE from crafted files that would otherwise fill the memory.

## 9. Printing the cutting instructions

**In the IDE:** right-click the `.grcode` file (in the editor or in the project view) or menu *Tools › Print cutting instructions …*. GreenGemCut saves the script, writes `my-stone.guide.html` next to the file and opens it in the browser. There print on A4 with **Ctrl+P** and take the printout to the machine.

At the top of the page – if given in the script – `designer` and `date` appear as a "Design: …" line under the stone name, and the `notes` as their own paragraphs under "Notes" before the table.

**On the command line:**

```bash
greencode build my-stone.grcode --export guide      # printable HTML page
greencode build my-stone.grcode --export guide-md   # as Markdown
```

This creates `my-stone.guide.html` – a standalone page that loads nothing from the internet: at the top the image of the four views (crown, side, pavilion, perspective), below a table you can print directly as PDF. Each row is a facet line of the script in **cutting order**: no., section, facet, angle, all index positions, cut rule and number of facets. A frosted facet is listed as "frosted – do not polish", and below the table there is a note which facets you must not polish after prepolishing. Below that are the stone's measurements. With `guide-md` you get `my-stone.guide.md` instead of the HTML page – the same table as Markdown.

Reading the table at the machine: you set angle and index on the machine, the cut rule says how deep to cut (`to the middle`, `to the girdle`, `distance … mm to the stone center`, `… mm below/above the girdle`, `meetpoint …`, `table … % of the width`).

## 10. Sharing cuts with Git/GitHub

If the project is under Git version control, GreenGemCut automatically creates an image of the finished stone next to every saved `.grcode` file: `my-stone.png` – realistic perspective, 800 × 800, white background. In the PNG metadata field `GreenGemCut-Skript-SHA256` is the hash of the script; GreenGemCut uses it to tell whether the image needs to be regenerated. A new PNG file is automatically added to version control (without asking).

In the commit dialog there is the checkbox **"Update cut images"** (default: on, saved per project). If it is set, the image of every committed `.grcode` file is re-rendered before the commit; if the changed image is not in the commit, a hint appears to select it as well – but you can still commit.

**Workflow with Git:** put the project under version control (*VCS › Enable Version Control Integration …* or `git init` in a terminal), save the `.grcode` file – after two seconds of quiet the image appears – run the commit and select the PNG with it, then push.

**Workflow with GitHub:** GreenGemCut brings the platform's GitHub plugin along. Login works **with a token only** – not via the browser and a JetBrains server (`account.jetbrains.com`).

1. **Create a token on github.com:** *Settings › Developer settings › Personal access tokens › Fine-grained tokens › Generate new token*. Select only that one repository, rights **Contents: Read and write** and **Metadata: Read** – nothing else.
2. **Enter it in GreenGemCut:** *Settings › Version Control › GitHub › + › Log In with Token…* – enter the token, done.
3. **Share the project:** *Git › GitHub › Share Project on GitHub* (menu *VCS* or *Git*), choose the repository name, Create – then just push as usual.

Treat the token like a password: never store it in project files, never pass it on, and if you suspect it is compromised, create a new one and delete the old one. Afterwards you can view and edit pull requests in the *Pull Requests* tool window of the IDE.

**Photos of rough stones stay local by default:** in the stone folder (`rohsteine/<name>/`) GreenGemCut creates a `.gitignore` that excludes photos and check images from the commit – only the rough stone model (`*.rough.json`) is shared. When receiving from the phone and when copying in the wizard, photos are also saved **without EXIF/XMP**, so without the recording location. If you want to share the photos after all, delete the `.gitignore` in the stone folder.

## 11. Command line

From the terminal (output of `greencode --help`):

```text
Usage: greencode <command> [options]

Commands:
  check <file>                  Check a Greencode script
  build <file> [options]        Check the script, compute the stone and export
    --export, -e <formats>      html, json, obj, stl, png, guide, guide-md (comma-separated; default: html)
    --out, -o <directory>       Target directory (default: next to the file)
  import <file.asc> [options]   Convert a GemCad .asc file to Greencode
    --out, -o <directory>       Target directory (default: next to the file)
    --width <mm>                Target width of the stone in mm (default: 10)
    --force                     Overwrite an existing .grcode file

From rough stone to cut:
  scan-sheet [--out <file.pdf>] Write the scan sheet for printing (default: scan-sheet.pdf)
  scan <photo-folder> [options] Compute the rough stone from phone photos on the scan sheet
    --out, -o <file>            Target file (default: <folder>.rough.json next to the folder)
    --name <text>               Name of the rough stone (default: name of the folder)
    --line <mm>                 Measured length of the 150 mm line, if the printer scaled it
    --dop <mm>                  Diameter of the dop (helps finding it and serves as a check)
    --wax <mm>                  Wax limit above the end of the dop shank (default: 3)
    --check-images <directory>  Write check images with the recognized outlines
  optimize <rough> --material <material> [options]
                                Find the best cut and save it as Greencode;
                                rough stone as .rough.json (from scan) or .stl
    --out, -o <directory>       Target directory (default: next to the rough stone)
    --families <list>           round, brilliant, oval, cushion, step (default: all)
    --tolerance <percent>       This much less light than the best cut is allowed
                                if the stone becomes heavier (default: 5)
    --margin <mm>               Safety margin to the surface of the rough stone (default: 0.25)
    --dop-side crown|pavilion   Which side sits on the dop (default: crown)
    --all                       Save all suggestions, not only the recommended one

Options:
  --help, -h                    Show this help
  --version                     Show the version
  --lang de|en                  Choose the language (default: system language)

Greencode files have the extension .grcode.
The HTML file shows the stone in 3D and opens in any browser;
the PNG image shows crown, side, pavilion and perspective.
Cutting instructions: "guide" writes a printable HTML page (A4, in the browser with Ctrl+P)
with an image of the four views, "guide-md" the same table as Markdown.
```

The `build` formats: `html` (3D view in the browser, standalone, no internet), `json` (machine data), `obj`/`stl` (3D models for CAD and 3D printing), `png` (image with crown, side, pavilion and perspective views), `guide` (printable HTML page with image, see section 9), `guide-md` (cutting instructions as Markdown).

**Language:** with `--lang de|en` (anywhere in the command) the command line switches language, e.g. `greencode --lang en --help`. Without `--lang` the system language applies. All commands and options also exist in German – the English names remain valid: `scan-sheet` = `scanbogen`, `--line` = `--linie`, `--wax` = `--kitt`, `--check-images` = `--kontrolle`, `--families` = `--familien`, `--tolerance` = `--toleranz`, `--margin` = `--abstand`, `--dop-side` = `--dop-seite` (`crown`/`pavilion` = `krone`/`pavillon`), `--all` = `--alle`, `--export guide`/`guide-md` = `anleitung`/`anleitung-md`. The cut families are called `round`, `brilliant`, `oval`, `cushion`, `step` in German. File names follow the name the format was chosen with (`guide` → `.guide.html`; the default scan sheet file in German is `scanbogen.pdf`); the HTML view gets `<html lang="de">` and German texts.

## 12. Common messages and what to do

The messages have a code `GC-…`; the complete lists are in the [specification, section 12](../spec/greencode-0.1.md) (German).

| Code | Message (short form) | What to do |
|---|---|---|
| GC-E032 | `gear` missing | add the line `gear 96` (index gear of the machine) |
| GC-E036 | `outline` missing | add the outline, e.g. `outline round 10 mm` |
| GC-E040 | Unknown material (with suggestion) | fix the typo or choose the material from the list |
| GC-E011 | Unknown property in the stone | check the keyword (e.g. `material`, `gear`, `symmetry`, `outline`, `girdle`, `designer`, `date`, `notes`) |
| GC-E029 | String missing after `designer`, `date` or `notes` | add the text in quotes, e.g. `designer "Name"` |
| GC-E031 | Stone property duplicated (except `notes`) | only the first one counts; remove the duplicate line |
| GC-E056 | Date not `YYYY`, `YYYY-MM` or `YYYY-MM-DD`, or an impossible day | correct the date, e.g. `date "2026-12-12"` |
| GC-E058 | For `pear`/`marquise` length not greater than width | swap the dimensions, e.g. `outline pear 12 x 8 mm` |
| GC-E057 | `preform` on a table line | remove `preform` from the table line |
| GC-W005 | `preform` and `frosted` together | remove `frosted` from the preform line (no effect) |
| GC-W013 | Preform still visible in the finished stone | adjust a later facet so the preform is cut away completely |
| GC-W011 | Facet is completely removed by later facets | usually intended → mark the line `preform`, otherwise adjust the facet |
| GC-E043 | Angle not between 0° and 90° | correct the angle |
| GC-E045 | Index outside the index gear | choose an index between 1 and `gear` |
| GC-E041 | Facet name duplicated | assign each facet name only once |
| GC-E050 | `meet` names an unknown or later facet | correct the names; the facet must be defined before |
| GC-E060 / GC-E061 | Meetpoint not determinable | choose another cut rule (`center`, `girdle`, `level`) or adjust the angle |
| GC-W020 | Pavilion angle below the critical angle | increase the angle, otherwise the stone looks dark there (window) |
| GC-W001 | No material given | add `material`, otherwise weight and material checks are omitted |

## 13. Limits and liability

GreenGemCut computes cut suggestions from a model of the rough stone or of the script. It does not replace expert judgment: **measure dimensions and position on the dop on the stone before cutting.** The photo-based rough stone function has not been tested with real stones yet. The project accepts no liability for damage to stones (sections 7 and 8 of the [license](../../LICENSE)). Details on licenses, privacy and trademarks are in the [README](../../README.en.md) (this file) and [README.md](../../README.md) (German).

## 14. Switching the language

GreenGemCut is available in English and German. You switch the language as you would in IntelliJ IDEA: *Settings › Appearance & Behavior › System Settings › Language and Region* – next to English, **Deutsch** is available there. After restarting the IDE, all GreenGemCut texts are German; the platform's own menus (*File*, *Edit*, …) stay English as long as English is set there. In *Settings › Plugins › Installed* this is the separate plugin **“GreenGemCut Deutsch”**; if you disable it, GreenGemCut runs in English.

If the IDE runs for the first time in English on a computer with German system language, GreenGemCut shows a one-time notification: "GreenGemCut gibt es auch auf Deutsch." with the buttons **Auf Deutsch umstellen …** (opens the *Language and Region* page; choose "Deutsch" there and the IDE offers the restart) and **Englisch behalten**.

The command line has its own language setting (`--lang de` or `--lang en`), see section 11.
