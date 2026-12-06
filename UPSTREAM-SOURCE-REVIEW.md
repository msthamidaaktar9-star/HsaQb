# Upstream project review and design notes

## Scope and honesty note

The earlier `NiceMind-OpenSource-Source-Collector.zip` contains only a repository manifest, a Python Git-clone collector, a GitHub Actions workflow, and documentation. It does **not** contain the nine upstream application source trees. This environment also could not resolve `github.com` for `git clone`, so the upstream source files were not locally available for line-by-line code review.

The project decisions below are based on the collector manifest and public upstream README / user documentation pages checked while preparing this project. No upstream application source code was copied into MindNest. MindNest is an independent implementation of common mind-mapping interactions.

## Reviewed public project documentation

| Project | What informed the product design | Public repository | License stated by upstream |
|---|---|---|---|
| Orbit for Android | Mind-map-first mobile interaction, branches, notes, tasks, presentation and export concepts | https://github.com/restless-dreams/orbit-android | GPL-3.0-or-later (verify the current repository LICENSE before reuse) |
| TriliumNext | Hierarchical notes, multiple content types, mind-map notes, canvas and tables | https://github.com/TriliumNext/Trilium | AGPL-3.0-or-later |
| AFFiNE CE | Combining documents, whiteboard/canvas, tables and workspace navigation | https://github.com/toeverything/AFFiNE | MIT for Community Edition; check component-specific notices |
| Mindolph | Mind-map editor, Markdown, CSV sheet, outline, local workspaces and export formats | https://github.com/mindolph/Mindolph | GPL-3.0 (check current branch) |
| Logseq | Outline-based note capture, tasks, local graph and mobile-first capture concepts | https://github.com/logseq/logseq | AGPL-3.0 |
| Logseq Mobile | Native mobile capture, offline editing and sync workflow | https://github.com/logseq/mobile | AGPL-3.0 |
| Drawnix | Mobile-friendly mind maps, flowcharts, canvas, autosave, undo/redo and image/JSON export | https://github.com/plait-board/drawnix | MIT |
| Pocket Trilium | Offline mobile knowledge base and optional sync-server workflow | https://github.com/Nriver/pocket-trilium | AGPL-3.0 |
| TriliumDroid | Android note tree, sync, note editor, canvas, note maps and versioning | https://github.com/FliegendeWurst/TriliumDroid | AGPL-3.0 with third-party component notices |

## Evidence links

- TriliumNext README and supported content types: https://github.com/TriliumNext/Trilium and https://github.com/TriliumNext/Trilium/blob/main/docs/User%20Guide/User%20Guide/Note%20Types.md
- TriliumNext mind-map note source format: https://github.com/TriliumNext/Trilium/blob/main/docs/User%20Guide/User%20Guide/Advanced%20Usage/Note%20source.md
- Drawnix feature overview: https://github.com/plait-board/drawnix/blob/develop/README_en.md
- Mindolph feature overview: https://github.com/mindolph/Mindolph
- Logseq Mobile overview: https://github.com/logseq/mobile
- Pocket Trilium overview: https://github.com/Nriver/pocket-trilium
- TriliumDroid overview and notices: https://github.com/FliegendeWurst/TriliumDroid
- AFFiNE Community Edition license statement: https://github.com/toeverything/AFFiNE

## How the review influenced MindNest

- A structured parent/child node graph with a single root was chosen for a clear mind-map and outline relationship.
- The same node can carry a title, free-form note, color, priority and completion state, combining lightweight planning with topic mapping.
- An outline view complements the visual map so the structure remains navigable on a phone.
- Local-first persistence and an optional PWA service worker keep the initial version usable without an account or remote server.
- JSON preserves the full MindNest document; Markdown and OPML provide portable outline exports; SVG and PNG provide visual exports.
- Search, collapse/expand, undo/redo and import/export are included as expected editor capabilities.

## Licensing

MindNest's own implementation in this repository is licensed under the MIT License. It does not bundle upstream source, upstream assets, fonts, or libraries. If you later copy or adapt code from an upstream repository, first review that exact file's license and all third-party notices; GPL/AGPL code can impose source-disclosure and redistribution obligations that are incompatible with simply relabeling a derivative as MIT.
