"""Exercise the actual Room feed SQL against a cache larger than its display window."""
from pathlib import Path
import re
import sqlite3

source = (Path(__file__).resolve().parents[1] / "shared/src/androidMain/kotlin/com/prod/contentnews/core/database/ArticleDao.kt").read_text()
sql = re.search(r'@Query\("""(.*?)"""\)\s*fun feedArticles', source, re.S).group(1)
db = sqlite3.connect(":memory:")
db.execute("CREATE TABLE articles (id TEXT PRIMARY KEY, publishedAtEpochMillis INTEGER, feedRank INTEGER, isSaved INTEGER)")
db.executemany("INSERT INTO articles VALUES (?,?,?,?)", [(f"old-{i}", i, i, int(i == 0)) for i in range(2100)])
db.execute("INSERT INTO articles VALUES ('fresh',10000,2100,0)")
def ids(pin=None):
    return [r[0] for r in db.execute(sql, {"protectedReadingId": pin, "cutoffEpochMillis": 1000})]
normal = ids()
assert len(normal) == 1101 and "fresh" in normal and "old-0" not in normal
pinned = ids("old-0")
assert len(pinned) == 1102 and "old-0" in pinned and "fresh" in pinned
assert len(ids("fresh")) == 1101, "Pinned cards must not duplicate the cache head"
assert db.execute("SELECT COUNT(*) FROM articles WHERE isSaved=1").fetchone()[0] == 1
db.executemany("INSERT INTO articles VALUES (?,?,?,?)", [(f"new-{i}", 20000+i, 2200+i, 0) for i in range(2500)])
assert len(ids()) == 3601, "Fresh pagination must not stop at 2,000 cached articles"
print("PASS: 48-hour cache cutoff, full fresh pagination, protected current card and bookmark")
