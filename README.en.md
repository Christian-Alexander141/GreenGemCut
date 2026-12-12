# GreenGemCut

**Open-source development environment for gemstone faceting.**

> *Deutsch:* [README.md](README.md) – die deutsche Fassung.

GreenGemCut makes gemstone cutting digitally describable, checkable and reproducible. A cut is written in **Greencode** – a text-based language for facets, angles and index positions. GreenGemCut checks the script for geometric and material problems, e.g. pavilion angles below the material's critical angle, and shows the resulting stone in 3D.

GreenGemCut is a standalone application built on the IntelliJ Platform. It installs on Linux (`.deb`, e.g. Linux Mint) and Windows (`.exe`). The project sees itself as a free, cross-platform alternative to commercial faceting design software.

![GreenGemCut: Greencode script in the editor, next to it the stone in the realistic view](docs/bilder/greengemcut-ide.png)

## What GreenGemCut can do

- **Greencode:** describe a cut as a short text file – facets, angles, index positions, cut rules, material, color. [Greencode 0.1 specification](docs/spec/greencode-0.1.md) (German) with five reference cuts.
- **Checking:** syntax, angles, indexes, meetpoints, material and critical angle – with plain-text messages (`GC-…`) and line numbers, directly in the editor.
- **3D view in the "Gem" tool window:** facet drawing or **realistic** with refraction, reflection, color and fire; frosted facets (`frosted`) are not polished and look matte.
- **Cutting instructions:** right-click the `.grcode` file › *Print cutting instructions …* (or `greencode build my-stone.grcode --export guide`) creates a printable page (A4, Ctrl+P) with an image of the four views and the table in cutting order – angle, index, cut rule per facet.
- **From rough stone to cut:** from 20–40 phone photos, GreenGemCut computes a 3D model of the rough stone and suggests matching cuts (menu *Tools › Rough stone* or command line). **Not yet tested with real stones** – always measure dimensions and position on the dop yourself. [Guide: photographing the rough stone](docs/en/photographing-rough-stones.md), [concept](docs/konzept-rohstein-zu-schliff.md) (German).
- **Import GemCad designs:** convert cuts from the GemCad software (`.asc`) to Greencode – in the IDE (*File › Import GemCad design (.asc) …* or right-click the `.asc` file) or with `greencode import design.asc`. [Section in the user guide](docs/en/user-guide.md#8-importing-gemcad-designs)
- **Editor:** highlighting, errors while typing, completion (Ctrl+Space), quick documentation (Ctrl+Q), jump to facet (Ctrl+Click), structure view, **Cut Wizard** for the skeleton.

Goals, milestones and decisions are in the [project plan](docs/projektplan.md) (German).

## What Greencode looks like

The [simple round cut](docs/spec/referenzschliffe/01-einfacher-rundschliff.grcode) (reference cut 1 of the specification, file in German):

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
        P1  angle 43.0  index 96  center      // pavilion main facets to the point (culet)
    }

    crown {
        C1  angle 37.0  index 96  girdle      // crown main facets to the girdle
        T   table ratio 55 %                  // table: 55 % of the stone width
    }
}
```

Each line in `pavilion` and `crown` is a tier in cutting order: name, angle, index on the index gear and how deep to cut. The symmetry `8 mirror` generates all symmetric positions from one index. More examples: [round brilliant, step cut, oval, cushion](docs/spec/referenzschliffe/) (German).

## Status

Early development. Next, Alex Schmitt reviews the specification and the reference cuts (F1/F2). The scope of release 0.1 is in the [project plan](docs/projektplan.md) (German), section 2.

## Documentation

- [User guide](docs/en/user-guide.md) – operate GreenGemCut without programming
- [Software documentation](docs/softwaredoku.md) (German) – project structure for developers
- [Greencode 0.1 specification](docs/spec/greencode-0.1.md) (German) – the language in detail, reference cuts, all messages
- [Project plan](docs/projektplan.md) (German) – goals, milestones, roles
- [Architecture decision records (ADRs)](docs/adr/README.md) (German)
- [Guide: photographing the rough stone](docs/en/photographing-rough-stones.md)

## Trying it out

```bash
./gradlew :greencode-cli:installDist -Pgreengemcut.withoutIde=true
greencode-cli/build/install/greencode/bin/greencode build docs/spec/referenzschliffe/02-rundbrillant.grcode
```

This prints the stone's measurements and writes `02-rundbrillant.html` next to the script. The file shows the stone in 3D and opens in any browser, even without an internet connection; it loads nothing from the web. More formats: `--export json,obj,stl,png,guide` (`png` is an image with the crown, side, pavilion and perspective views; `guide` is the cutting instructions as Markdown). Check only: `greencode check <file>`. All commands and options: `greencode --help` – details in the [user guide](docs/en/user-guide.md).

### Trying the rough-stone-to-cut workflow

```bash
greencode scan-sheet                                      # scan sheet as PDF, print at 100 %
greencode scan rough/tourmaline-01 --dop 6 \
    --check-images rough/tourmaline-01/check              # photos → tourmaline-01.rough.json
greencode optimize rough/tourmaline-01/tourmaline-01.rough.json \
    --material tourmaline                                  # best cuts → .grcode
```

Here `greencode` stands for `greencode-cli/build/install/greencode/bin/greencode`. Instead of photos, `optimize` also accepts an STL file, e.g. from a 3D scanner.

## Project structure

| Module | Contents |
|---|---|
| [`greencode-lang`](greencode-lang) | Lexer, parser, syntax tree, messages |
| [`gem-geometry`](gem-geometry) | Geometry engine: facet planes, stone body, measurements |
| [`gem-materials`](gem-materials) | Material database (refractive index, hardness, density …) with varieties and typical colors |
| [`greencode-compiler`](greencode-compiler) | Checks and translation into the cut model, exports (JSON, OBJ, STL, cutting instructions) |
| [`greencode-cli`](greencode-cli) | Command-line tool `greencode` |
| [`gem-viewer`](gem-viewer) | 3D view of the stone (Java2D, drawn or realistic) for the IDE and the image export |
| [`gem-optics`](gem-optics) | Light simulation: how much light a cut returns, and ray tracer for the realistic view |
| [`gem-rough`](gem-rough) | Rough stone as 3D model, STL import, `.rough.json` file format |
| [`gem-scan`](gem-scan) | Rough stone from phone photos on the scan sheet |
| [`gem-optimizer`](gem-optimizer) | Automatic cut search for a rough stone |
| [`intellij-plugin`](intellij-plugin) | Editor, error display, Cut Wizard, "Gem" tool window and "Rough stone" menu; core of the GreenGemCut IDE |
| [`ide`](ide) | The standalone GreenGemCut IDE: product definition and building the `.deb` and `.exe` installers |
| [`emulator-web`](emulator-web) | 3D view for the HTML export (own canvas renderer, no third-party library) |
| [`docs`](docs) | Project plan, language specification, architecture decisions |

The core modules do not depend on IntelliJ ([ADR 0001](docs/adr/0001-kern-ohne-intellij-abhaengigkeit.md) (German)); how the modules work together is described in the [software documentation](docs/softwaredoku.md) (German).

## Building

Requirement: JDK 21 or newer. Gradle is loaded automatically via the wrapper.

```bash
./gradlew build                                  # build and test everything
./gradlew build -Pgreengemcut.withoutIde=true    # core modules only, without the IDE download
./gradlew :intellij-plugin:runIde                # start IntelliJ IDEA with the plugin
./gradlew :greencode-cli:installDist             # build the command-line tool
greencode-cli/build/install/greencode/bin/greencode --version
```

The plugin module downloads IntelliJ IDEA on first build (several GB). If you only work on the core modules, skip that with `-Pgreengemcut.withoutIde=true`.

The installable GreenGemCut IDE (`.deb` and `.exe`) is built from the IntelliJ Platform sources. The first build takes several hours and needs about 60 GB of disk space. Instructions in [`ide/README.md`](ide/README.md) (German); general build details in the [software documentation](docs/softwaredoku.md) (German).

## Contributing

Contributions are welcome – code as well as expert feedback from gemstone cutters. Details in [CONTRIBUTING.md](CONTRIBUTING.md); the [code of conduct](CODE_OF_CONDUCT.md) applies.

## License

- Software: [Apache License 2.0](LICENSE); notes on third-party code and bundled libraries in [NOTICE](NOTICE)
- Greencode language specification ([`docs/spec/`](docs/spec)): [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.en), so Greencode can be freely implemented by other software and machine manufacturers

See [ADR 0011](docs/adr/0011-apache-lizenz.md) and [ADR 0003](docs/adr/0003-lizenzen.md) (German). The legal review of the project (licenses, privacy, trademarks, liability) is in [`docs/rechtspruefung.md`](docs/rechtspruefung.md) (German); the privacy notice for users in [`docs/datenschutz.md`](docs/datenschutz.md) (German).

GreenGemCut computes cut suggestions from a model of the rough stone. Check dimensions and position on the dop on the stone before cutting; the project accepts no liability for damage to stones (sections 7 and 8 of the [license](LICENSE)).

GreenGemCut is built on the IntelliJ Platform. "IntelliJ" and "JetBrains" are trademarks of JetBrains s.r.o.; GreenGemCut is not a product of JetBrains. GemCad and Gem Cut Studio are programs by other makers; GreenGemCut is not affiliated with them.
