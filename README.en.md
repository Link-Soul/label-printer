# 🏷️ Label Print · Open-Source Shipping Label Printing Service

[简体中文](README.md) | **English**

> **Drag, drop, design any shipping label. Click once, print a whole batch as a single PDF.**
>
> An out-of-the-box, frontend/backend separated, fully self-hosted **visual label template designer + batch PDF generator**.

![Java](https://img.shields.io/badge/Java-8%20~%2021-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.7.18-6DB33F?logo=springboot)
![Vue](https://img.shields.io/badge/Vue-3.4-42b883?logo=vuedotjs)
![PDFBox](https://img.shields.io/badge/PDFBox-2.0.31-red)
![License](https://img.shields.io/badge/License-MIT-blue)
![PRs](https://img.shields.io/badge/PRs-welcome-brightgreen)

[📸 Screenshots](#-screenshots) · [Key Features](#-key-features) · [⚡ Quick Start](#-quick-start-in-30-seconds) · [Documentation](#-documentation) · [Use Cases](#-use-cases)

---

## 🎬 What Is This?

**Label Print** is a dedicated service for shipping label printing:

- A designer drags order numbers, recipients, addresses, barcodes, and images onto a custom-sized page in the browser — just like arranging slides — and saves it as a template.
- Your business system only sends a template ID and a list of order IDs. The backend resolves the data, renders a **single multi-page PDF**, and returns it to the browser for download and printing.

No browser plug-ins, no printer drivers, no Chrome / wkhtmltopdf / Office / external rendering service required.

> You are not just "calling a print API" — you are using a **PDF layout engine purpose-built for shipping labels**.
> A demo template and demo orders are bundled: **see real results within 30 seconds**.

---

## 📸 Screenshots

### 🎨 Visual Drag-and-Drop Designer

![Visual drag-and-drop designer](docs/images/designer.jpg)

<p align="center"><sub>Rulers, grid, and millimeter-level positioning for text, fixed text, barcodes, and images; edit live in the right-hand property panel — what you see is what you print</sub></p>

### 📄 Batch PDF Output

<table>
  <tr>
    <td align="center" width="65%">
      <img src="docs/images/pdf-preview.jpg" alt="Multi-page shipping label PDF generated in one batch" />
      <br/><sub>168 label pages generated in a single PDF and previewed/printed directly (page 60 shown: real CODE128 barcode and image element)</sub>
    </td>
    <td align="center" width="35%">
      <img src="docs/images/pdf-properties.png" alt="PDF properties: 168 pages, 100×150mm" width="300" />
      <br/><sub>PDF ≈ 313KB, 168 pages, 100×150mm portrait</sub>
    </td>
  </tr>
</table>

---

## ✨ Key Features

### 🎨 1. Visual Drag-and-Drop Designer — What You See Is What You Print

A full-screen canvas designer with **millimeter (mm)** precision. Moving, resizing, rotating, and aligning elements are reflected directly in the final PDF.

| Capability | Description |
| --- | --- |
| 🖱️ Drag & drop layout | Move elements freely, resize with the bottom-right handle, rotate 0° / 90° / 180° / 270° |
| 📏 Rulers & grid | Horizontal/vertical rulers, 10mm grid, 1x–10x zoom, fit-to-canvas, wheel zoom for canvas/elements |
| 🧱 Four element types | **Dynamic text** (bound to business fields), **fixed text**, **1D barcode**, **image** |
| 🎯 Field binding | Pick a data source and the designer lists bindable fields (with aliases and sample values); live text/barcode preview |
| 🖼️ Background reference | Upload a background image with adjustable opacity to help alignment; it guides design only and is never printed |
| ⚙️ Template management | Paged list, search, create, edit, detail, enable/disable, delete, batch logical delete |

<details>
<summary><b>What can be controlled in the designer?</b></summary>

- **Text**: font, size (6–72pt), bold, line spacing, left/center/right alignment, auto wrapping, auto clipping by height, rotation
- **Fixed text**: static titles, descriptions, footers — independent of business data
- **Barcode**: CODE128 / CODE39 / EAN13, configurable height, WYSIWYG width with standard quiet zones included
- **Image**: upload image elements (JPG/PNG/GIF, ≤ 5MB) with precise position, size, and rotation
- **Paper**: custom width/height (10–500mm), mm / pt units, portrait / landscape
- **Preview**: text uses field sample values; barcodes use real CODE128 module counts, staying close to the printed result

</details>

### 🚀 2. Low-Level PDF Drawing — Faster, Smaller, Sharper

The core technical difference: **labels are not screenshots of HTML pages or stitched images. They are written directly as PDF instructions via a low-level PDF library.**

The backend uses **Apache PDFBox**'s `PDPageContentStream` to draw text, rectangle-based barcodes, and images page by page:

- **No browser startup overhead** — no Headless Chrome/Chromium, no page loading, font rendering, or screenshotting
- **No HTML → PDF middleware** — no layout engine differences, CSS compatibility issues, or rasterization
- **Pure vector output** — text is written into embedded font content streams; CODE128 and other barcodes are drawn as **vector rectangles**, remaining sharp at any scale and easier to scan
- **One request = one multi-page PDF** — a batch is drawn page by page in a single call; the client receives one file with **no repeated requests and no extra PDF merging**
- **Per-document font & image caching** — each font is parsed once and each image is loaded once per PDF, then reused across pages
- **In-memory streaming** — the PDF is assembled into a byte stream and returned in one HTTP response, with no temporary files or disk round-trips
- **Stable, reproducible output** — pure server-side Java rendering, independent of client OS, browser version, or printer driver

For intuition: a 100×150mm label with a Chinese title, multi-line address, amount, CODE128 barcode, and an image typically produces a PDF of **a few dozen KB** — not several MB of page screenshots.

#### ⚡ Real Benchmark

```text
面单PDF生成完成, 总页数=576, 耗时: 476ms, 缓存字体数=2, 缓存图片数=1
(Label PDF generation completed: total pages=576, elapsed: 476ms, cached fonts=2, cached images=1)
```

![Label PDF generation log: 168 pages in 269ms](docs/images/log-image.png)

<p align="center"><sub>Actual runtime log: 168 label pages generated in one batch in 269ms (2 fonts and 1 image cached)</sub></p>

| Scenario | Result |
| --- | --- |
| **Batch of 576 label pages** (2 fonts and 1 image cached and reused across the document) | **476ms total — ~0.83ms/page** |
| **Batch of 168 label pages** (2 fonts and 1 image cached and reused across the document) | **269ms total — ~1.6ms/page** |
| 3-page demo template | PDF ≈ **24.9 KB** |
| 2-page template with image, rotated fixed text, and barcode | PDF generation ≈ **139ms** |

> The numbers above are development-machine examples; actual timings vary with element complexity, font/image size, and hardware.
> The real advantage is not a single number — it is that **the entire pipeline involves no browser, no bitmaps, and no external services**: one request, one document, each font/image parsed once, and the benefit of caching grows with page count.

### 🧩 3. Label Elements — Fonts, Images, Barcodes, Text

#### 🔤 Fonts

- Three bundled, commercially usable open-source fonts (SIL OFL 1.1): **Source Han Sans SC**, **Noto Sans KR**, **Nanum Gothic**
- Each font supports **regular + bold** weights, selected automatically; regular is used as fallback when no bold file exists
- Fonts are **embedded in the PDF** — no missing fonts or layout shifts across devices or printers
- Chinese, English, digits, and common symbols supported; to add a `.ttf`, drop it into the fonts directory and register one enum entry — the designer dropdown updates automatically

#### 🖼️ Images

- Place images anywhere on a label (logo, stamp, signature, QR-code image, etc.)
- Uploaded images are referenced by `fileId`; the backend reads them by ID and verifies the label folder type at print time — **external URLs are never trusted, eliminating SSRF by design**
- Supports JPG / JPEG / PNG / GIF, up to 5MB per image
- Images are drawn into the element rectangle in the PDF, and can be scaled and rotated

#### 📊 Barcodes

- **CODE128**, **CODE39**, **EAN13** 1D barcodes
- Drawn as **vector rectangles** rather than bitmaps: crisp printing and small file size
- Height adapts to the element height (or can be set via `barcodeHeight`); standard left/right quiet zones included
- Designer width equals visible barcode width (WYSIWYG); empty values fail explicitly instead of producing a fake barcode

#### ✍️ Text

- **Dynamic text** bound to data-source fields: multi-line, auto wrapping by element width, auto clipping by element height
- Font, size, bold, line spacing, left/center/right alignment, and rotation are all independently configurable
- **Fixed text** for titles, notes, and footers — no business data required
- Proper Chinese rendering via embedded fonts (Source Han Sans, etc.) — no garbled characters or tofu boxes

#### 📐 Paper & Batches

- Custom paper size: 10–500mm, **mm / pt** units, **portrait / landscape**
- A single request renders a batch of pages; default limit is 1000 pages, configurable
- Download filename is generated automatically from template name + timestamp; Chinese filenames are URL-encoded

### 🔌 4. Business Data Sources — One Annotation Away

Label fields are not hard-coded into templates. Any Spring bean can be a data source:

```java
@LabelData("Order label data")
public class OrderLabelDTO {
    @LabelFieldDesc(value = "Order No.", order = 1, previewValue = "ORD20260001")
    private String orderNo;
    // ...
}

@Service("orderLabelDataService")
public class OrderLabelDataService {
    @LabelDataSource("Order data")
    public List<OrderLabelDTO> listByIds(List<String> ids) {
        // Replace with your own database query / remote call
        return orderMapper.selectBatchIds(ids);
    }
}
```

- All `@LabelDataSource` methods are discovered automatically at startup and appear in the designer dropdown
- `@LabelData` DTO fields, aliases, and preview values are derived automatically
- At print time, only annotated public methods with a valid signature can be invoked reflectively — a **clear security boundary**
- Field order, aliases, and sample values are declared on the DTO, fully decoupling templates from business code

### 📦 5. Out of the Box, Ready for Production

- **Zero-config startup**: embedded H2 file database + local disk image storage by default; no MySQL, Redis, or middleware to install
- **Built-in demo**: the first startup creates template `OrderLabel100x150` and demo orders `1001`–`1006` — print immediately after opening the page
- **One-step MySQL switch**: complete schema script and `mysql` profile included
- **Truly separated frontend & backend**: standalone Spring Boot jar and standalone Vue 3 + Vite build; same-origin or cross-origin deployment
- **JDK 8–21 compatible**: defaults to JDK 21 for development/build while the same core code runs on JDK 8 / 17 / 21
- **Small, readable codebase**: clean core label module, easy to extend and embed into your own system

---

## 🆚 Why Not a Browser/HTML Printing Approach?

| Aspect | Headless browser + HTML print | **This project: direct PDFBox drawing** |
| --- | --- | --- |
| Runtime dependency | Requires Chromium/Chrome or similar | Pure Java library inside your app |
| Startup & memory | Slow browser process, high footprint | Rendered in-process, no extra process |
| Output consistency | Affected by CSS, fonts, browser version | PDF-instruction-level control, reproducible |
| Barcodes & text | Easily rasterized or affected by fonts | Text and barcodes stay vector |
| Batch printing | Long page-generation/merge pipeline | One request outputs **a single multi-page PDF** |
| File size | Large after screenshots/rasterization | Vector content, typically tens of KB |
| Self-hosting | Large images, complex environment | One jar + static frontend |

---

## 📦 Built-in Demo

The project includes a 100×150mm order label template with:

- Fixed title text
- Order number / recipient / phone / address
- Product name, order amount, sender, remarks
- CODE128 barcode of the order number
- Footer thanks message

The demo data source provides orders **`1001`–`1006`**. Click the tags on the "Print" page to fill them in and generate a PDF.

---

## 🚀 Quick Start in 30 Seconds

### 1. Start the backend (JDK 21 by default; JDK 8/17/21 compatible)

```bash
cd backend
mvn spring-boot:run
# or build and run the jar
mvn clean package -DskipTests
java -jar target/label-print-backend.jar
```

- Backend URL: `http://localhost:8080/api`
- Data directory: `backend/data/` is created automatically on first startup
- Default template: `OrderLabel100x150` is seeded automatically

### 2. Start the frontend

```bash
cd frontend
npm install
npm run dev
```

### 3. Open your browser

Visit **http://localhost:5173** 🎉

- Go to the "Print" page, pick a few demo order IDs, click "Generate PDF Batch" — the browser downloads the file
- Go to the "Templates" page, create or edit a template to try the drag-and-drop designer

> For production, run `npm run build` to produce `frontend/dist/`, then serve it with Nginx and reverse-proxy `/api` to the backend.
> See [Deployment & Configuration](docs/DEPLOYMENT.md) for Nginx examples and the MySQL switch.

---

## 🧭 Use Cases

- 🛒 **E-commerce / warehousing / logistics**: shipping labels, picking lists, carton marks, return labels in batches
- 🏭 **Factories / retail**: product labels, asset tags, price tags, material identification
- 🏢 **Internal enterprise systems**: embed customizable printing into ERP, WMS, OMS, CRM
- ☁️ **SaaS providers**: offer tenant-configurable label template design and printing
- 🔒 **Private / intranet deployments**: data never leaves your network, with no browser printing service or third-party cloud print

---

## 🗂️ Project Structure (Brief)

```text
label-print/
├── README.md                 # Chinese README
├── README.en.md              # English README (this file)
├── docs/                     # Development, API, deployment, compatibility docs (Chinese)
├── backend/                  # Standalone backend: Spring Boot + MyBatis-Plus + PDFBox + ZXing
│   ├── src/main/java/com/labelprint/
│   │   ├── label/            # Core: template management, data-source discovery, print orchestration, PDF engine
│   │   ├── file/             # Image upload and preview
│   │   ├── demo/             # Built-in demo data source
│   │   └── config/           # Default-template seeding and shared configuration
│   ├── src/main/resources/fonts/   # Bundled open-source fonts
│   └── sql/mysql-schema.sql
└── frontend/                 # Standalone frontend: Vue 3 + Vite + Ant Design Vue
    └── src/views/
        ├── label-template/   # Template list + full-screen drag-and-drop designer
        └── label-print/      # Batch printing page
```

---

## 📚 Documentation

> Detailed docs are currently written in Chinese; English versions are welcome as PRs.

| Document | Contents |
| --- | --- |
| [Development & Extension Guide](docs/DEVELOPMENT.md) | Data-source extension, template element JSON fields, modules, secondary development |
| [API Reference](docs/API.md) | All REST endpoints, response envelope, print/upload examples |
| [Deployment & Configuration](docs/DEPLOYMENT.md) | Requirements, Nginx deployment, MySQL switch, configuration, fonts, security notes |
| [JDK 8/17/21 Compatibility Report](docs/COMPATIBILITY.md) | Core code language/API scan, reflection audit, per-JDK verification |
| [Font Sources & Adding Fonts](backend/src/main/resources/fonts/FONTS.md) | Bundled font licenses and how to add fonts |

---

## 🤝 Contributing

Issues, PRs, and ⭐ Stars are welcome:

- Found a bug or have an idea? Open an issue.
- Want to add a new element type (e.g. QR code, checkbox), a new barcode format, or improve the PDF engine? PRs are welcome.
- If your data-source integration pattern is useful, feel free to add it to the docs or examples.

## 📄 License

- Project code: [MIT License](LICENSE)
- Bundled fonts: SIL Open Font License 1.1 — see [FONTS.md](backend/src/main/resources/fonts/FONTS.md)

## 🙏 Acknowledgements

This project is extracted and refactored from the label printing module of a scaffolding project (original author: Link), retaining and polishing the core ideas of the drag-and-drop designer and PDF engine. Thanks to the original author and the open-source community.
