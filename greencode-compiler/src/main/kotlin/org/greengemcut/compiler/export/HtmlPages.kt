package org.greengemcut.compiler.export

/**
 * Content Security Policy for the self-contained HTML pages GreenGemCut writes (3D viewer export, printable
 * cutting guide): only the page's own inline scripts and styles and embedded data URIs are allowed, nothing
 * is fetched from the network (ADR 0012), so opening a shared page does not pass the viewer's IP address to anyone.
 */
const val HTML_PAGE_CSP =
    "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; form-action 'none'; base-uri 'none'"
