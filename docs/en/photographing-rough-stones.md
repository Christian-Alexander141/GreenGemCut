# Guide: photographing the rough stone and getting a cut suggestion

> *Deutsch:* [Anleitung: Rohstein fotografieren](../anleitung-rohstein-fotografieren.md)

With this guide, 20–40 phone photos become a 3D model of the rough stone. GreenGemCut then finds the cut with the best light return that fits into the stone, and saves it as a Greencode file.

**You need:**

- a printer,
- a phone,
- the rough stone, already **waxed onto the dop**,
- something to hold the dop vertical: a dop stand, a block of wood with a hole, or modeling clay,
- a bright cardboard as background,
- a caliper (recommended).

---

## 1. Printing the scan sheet

- **In the IDE:** menu *Tools › Rough stone › Print scan sheet …*
- **On the command line:** `greencode scan-sheet`

How to print:

1. Print in **original size**: "100 %" or "Actual size". Do not choose "Fit to page".
2. Measure the line at the bottom of the sheet with the caliper. It must be 150 mm long.
3. If it differs, note the measured value. You enter it when reading in, then GreenGemCut scales the measurements correctly.

You can reuse the sheet again and again. It must lie flat and must not be creased.

## 2. Setup

```
            bright cardboard (background)
            ┌───────────────────────┐
            │                       │
            │          ◆  ← stone   │
            │          │  ← dop     │
            │         ▐█▌ ← stand    │
   ─────────┴──────[ scan sheet ]────┴─────────
```

1. Lay the scan sheet flat on the table.
2. Place the dop **vertically** on the cross in the middle. Slight tilts are measured along by GreenGemCut, they do no harm.
3. The stone should stand **4–8 cm above the paper**.
4. Turn the **mark on the dop** toward the arrow "0°". If your dop has no mark, draw a line with a waterproof pen. The suggestions later state which index position of the index gear this marking should point to.
5. Put a **bright, even background** behind the sheet, e.g. white cardboard or a tablet with a white image.
6. Ensure **even light**: daylight or two lamps from the side. Avoid hard shadows and reflections.
7. Keep the free area around the cross clear.

The dop wax should taper as a **cone** toward the dop, not as a flat rim. The camera cannot see under an overhanging rim.

## 3. Photographing

Take **20–40 photos all around the stone**. The easiest way is to turn the sheet with the dop step by step and leave the phone and background in place. The phone can rest on a stack of books.

| Height of the phone | Count | What is visible behind the stone |
|---|---|---|
| **low**: 10–20° above the stone, about at stone height | 10–14 | the bright cardboard |
| **steep**: 50–70° above the stone | 10–14 | the free area of the sheet |
| **from above**: almost vertical | 3–6 | sheet |

**Avoid heights between 25° and 45°.** There the black markers sit exactly behind the stone and disturb the outline.

For every photo:

- **At least 6 markers fully in the image**: not cut off, not covered.
- **The stone fully in the image and sharp.** Tap the stone on the display so the camera focuses on it.
- Distance about **15–25 cm**.
- **Do not zoom**, always use the same camera of the phone. No portrait mode, no filters.
- Do not mix landscape and portrait orientation.

**Transferring the photos – easiest directly from the phone:** in the Cut Wizard on the **Photos** page, click **Connect phone**. The wizard shows a **QR code** and below it the **address**. Scan the QR code with the phone or type the address into the phone's browser. Phone and computer must be in the **same Wi-Fi network** (Windows asks about the firewall the first time: allow "Private networks"). Every photo lands immediately in the stone folder (`rohsteine/<name>/`) and is checked; receiving ends when you leave the page or close the wizard. Nothing is transferred to the internet ([privacy notice](../datenschutz.md) (German), [ADR 0016](../adr/0016-fotos-vom-handy-ueber-das-heimnetz.md) (German)). The photos are saved **without EXIF/XMP**, so without the recording location; the computer removes this data on receipt. The transfer is not encrypted: on someone else's Wi-Fi network, better copy the photos with a USB cable.

**Alternative as before:** create a separate folder for each stone, e.g. `rohsteine/turmalin-01/` in the cut project. Copy the photos there via USB cable or a cloud folder. GreenGemCut reads **JPEG and PNG**. iPhones save in HEIC format by default. Set *Settings › Camera › Formats › Most Compatible* there beforehand.

## 4. Computing the rough stone

- **In the IDE:** right-click the photo folder › *Rough stone from photos …*
- **On the command line:**

  ```bash
  greencode scan rough/tourmaline-01 --dop 6 --check-images rough/tourmaline-01/check
  ```

The inputs:

| Input | Meaning |
|---|---|
| Measured check line | The length of the 150 mm line, if the printer scaled it (`--line 149.5`) |
| Dop diameter | Optional. Helps to find the dop and checks the scale (`--dop 6`) |
| Wax limit | From which height above the end of the bare dop the stone may be used. Default: 3 mm (`--wax 3`) |

Depending on the computer and number of photos, the computation takes about half a minute to two minutes. Afterwards the folder contains:

- the rough stone file `tourmaline-01.rough.json`,
- in the subfolder `check` one check image per photo.

## 5. Checking

Look at a few check images, especially low and steep ones:

- **Green** is the outline of the computed model. It must lie close to the stone.
- **Orange** is the outline GreenGemCut recognized in the photo.
- **Blue** are the dop axis and the ring of the wax limit. The ring must lie **above the wax**. If it lies in the wax, recompute the stone with a larger wax limit.

The message after reading in states:

- how many photos were used,
- the mean error (good: below 1 pixel),
- the measurements above the wax limit,
- the measured dop diameter.

**Compare the dop diameter with the caliper.** If it differs by more than about 0.1 mm, the scale is off. Then check the check line and the photos.

## 6. Getting a cut suggestion

- **In the IDE:** right-click the `.rough.json` file › *Suggest a cut for the rough stone …*. After reading in, you can also go directly via the notification.
- **On the command line:**

  ```bash
  greencode optimize rough/tourmaline-01/tourmaline-01.rough.json --material tourmaline
  ```

Choose material and cut families. Two settings determine the result:

- **Light tolerance** (default 5 %): light performance before weight. Of all cuts that are at most this much darker than the brightest, the **heaviest** is recommended.
- **Safety margin** (default 0.25 mm): this much material at least remains between the finished stone and the surface of the rough stone.

The list shows the recommended cut (→) and the best of each other family, each with light return, weight and yield. *Save and open* writes the cut as a `.grcode` file next to the rough stone. At the top of the file:

- **Mark on the dop:** which index position of the index gear the mark should point to,
- **heights above the wax limit** of table, girdle and culet.

After that it is a normal Greencode script: you can change it, check it and view it in the "Gem" tool window.

## Limits

- **Dents and indentations** are not visible in any outline. The model fills them in. The safety margin absorbs small dents. With large dents the suggestion is too big: check yourself whether the cut fits.
- **Completely clear stones without a dark rim** are hard to separate from the background. A darker background does not help then; better use side light that emphasizes the edges. Check the check images especially carefully.
- **Inclusions, cracks, color zones and the crystal axis** are not recognized by GreenGemCut in the photos. You have to consider them yourself.
- The light return currently evaluates only **brightness**, not fire and scintillation. The ranking is a suggestion, not a guarantee.
