# Rules reference (development only — not shipped in the mod jar)

- `srd-5.2.1.txt` — text extracted (`pdftotext`) from the official PDF
  https://media.dndbeyond.com/compendium-images/srd/5.2/SRD_CC_v5.2.1.pdf
- (Removed 2026-12-15: the adkinn/srd-5.2.1 JSON. Its Open5e source `wotc-srd` contains SRD **5.1** numbers,
  e.g. Zombie HP 3d8+9 and Iron Golem 20d10+100, where the 5.2.1 PDF says 2d8+6 and 24d10+120.)

Attribution: This work includes material from the System Reference Document 5.2.1 ("SRD 5.2.1") by Wizards of
the Coast LLC, available at https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the Creative Commons
Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.

The text file is an unmodified text extraction. It is CC-BY-4.0, not MIT.

Searching: `grep -n -i 'surprise' docs/reference/srd-5.2.1.txt` — the text follows the PDF reading order;
section headings are on their own lines (e.g. `Hide [Action]`, `Invisible [Condition]`).

Caveat: stat blocks are two-column in the PDF, so their lines can interleave with the neighbouring block.
Always confirm numbers by reading the block's own lines (name → AC → HP → Speed → Initiative).
