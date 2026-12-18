"""Validate the isolated Homestead ConnectorProbe run with -Dbushify.qa.roads=true."""
from pathlib import Path
import re
import sys

log = Path(sys.argv[1]).read_text(encoding="utf-8", errors="replace")
assert "[Bushify] Integrated Villages disables vanilla villages=true" in log, "Expected Homestead config"
assert "All dimensions are saved" in log, "World save incomplete"
for sample in log.split("ROAD_CHECK ")[1:]:
    result = re.search(r"ROAD_RESULT villages=2 paths=(\d+) deck=(\d+) posts=(\d+) covered=(\d+)/(\d+)", sample)
    if not result or "ROAD_BRIDGE " not in sample:
        continue
    paths, deck, posts, covered, total = map(int, result.groups())
    if paths and deck and posts and 0 < covered <= total:
        print(sample.splitlines()[0])
        print(result.group(), "rows with road materials: {:.1%}".format(covered / total))
        break
else:
    raise SystemExit("No village pair with both paths and bridge in generated chunks")
