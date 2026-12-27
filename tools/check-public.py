"""Check the tracked release tree and README anchors without sending network requests."""
from pathlib import Path
import re
from xml.etree import ElementTree as ET
import hashlib

root = Path(__file__).resolve().parents[1]
readme = (root / "README.md").read_text(encoding="utf-8")
headings = [re.sub(r"[^a-z0-9 -]", "", t.lower()).replace(" ", "-")
            for t in re.findall(r"^## (.+)$", readme, re.M)]
links = re.findall(r"\]\(#([^)]+)\)", readme)
assert links and all(headings.count(link) == 1 for link in links), links
for image in re.findall(r'<img src="([^"]+)"', readme):
    assert (root / image).is_file()
config = root / "app/src/main/res/values/report_config.xml"
assert not (ET.parse(config).find(".//string[@name='report_endpoint']").text or "").strip()
script = (root / "report-service/apps-script/Code.gs").read_text(encoding="utf-8")
for field in ("FINCKET_SENDER", "FINCKET_RECIPIENT"):
    assert re.search(r"const " + field + r"\s*=\s*'';", script)
for file in root.rglob("*"):
    if not file.is_file() or {".git", ".gradle", "build"} & set(file.parts):
        continue
    assert "Private-Setup" not in file.parts
    assert file.name != "local.properties"
    assert file.suffix.lower() not in {".jks", ".keystore", ".p12", ".pfb", ".apk", ".aab", ".db", ".pem", ".key"}
    if file.suffix in {".xml", ".java", ".md", ".gs", ".kts", ".yml"}:
        assert not re.search(rb"script[.]google[.]com/macros/s/AKfy[\w-]{25,}", file.read_bytes()), file
for model, expected in {
 "ara": "e3206d3dc87fd50c24a0fb9f01838615911d25168f4e64415244b67d2bb3e729",
 "eng": "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2",
 "fas": "db1c0a91208aff00d3cf1ed2c1d23f76419afd5f024688b4f71adc3f2ce4a505",
}.items():
    path = root / "app/src/main/assets/tessdata" / (model + ".traineddata")
    assert hashlib.sha256(path.read_bytes()).hexdigest() == expected
print(f"Verified {len(links)} internal links, report template, file exclusions and three OCR models.")
