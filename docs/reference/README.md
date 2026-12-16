# Rules reference (development only — not shipped in the mod jar)

- `srd-5.2.1.txt` — text extracted (`pdftotext`) from the official PDF
  https://media.dndbeyond.com/compendium-images/srd/5.2/SRD_CC_v5.2.1.pdf
- `srd-5.2.1-monsters.json`, `srd-5.2.1-conditions.json` — structured data from
  https://github.com/adkinn/srd-5.2.1 (`data/`), sourced via the Open5e API, CC-BY-4.0.

Attribution: This work includes material from the System Reference Document 5.2.1 ("SRD 5.2.1") by Wizards of
the Coast LLC, available at https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the Creative Commons
Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.

The JSON files were converted to structured form by Adam Kinney (adkinn/srd-5.2.1); the text file is an
unmodified text extraction. These files are CC-BY-4.0, not MIT.

Searching: `grep -n -i 'surprise' docs/reference/srd-5.2.1.txt` — the text follows the PDF reading order;
section headings are on their own lines (e.g. `Hide [Action]`, `Invisible [Condition]`).
