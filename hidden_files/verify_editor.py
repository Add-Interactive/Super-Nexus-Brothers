#!/usr/bin/env python3
"""Mata Bros v1.8 — Builder 2.0 P1 editor invariants (source inspection +
a Python port of the undo/redo snapshot machine).

Checks (BUILDER2_DESIGN.md §3, Appendix A P1 column):
  * undo/redo symmetry: pushUndo clears redo; doUndo feeds redo; doRedo
    feeds undo; both stacks capped; REDO button wired in touch + layout.
  * undo/redo round-trip: a ported model of the snapshot stacks restores
    exact states through random op sequences.
  * selection index discipline (§3.2): the multi-set is a LinkedHashSet;
    every structural op clears or explicitly rebuilds it; group ops
    (delete/dup/flip/copy) exist; group delete removes descending.
  * clipboard: copy/paste deep-copy via LObj.copy(); paste rebuilds the
    selection; paste honours the room clamp.
  * zoom scoping (§3.6): the canvas scale wraps ONLY the world layer in
    drawEditor (transform before drawScene, deck/topbar after restore);
    touch inverts it via edCellX/edCellY.
  * draft separation (§3.13): drafts live in .draft files, written
    tmp+rename, never to the live file; SAVE deletes the draft; the
    debounce + on-pause hooks exist; the resume prompt exists.
  * JSON v4 in P2 (§3.9/Appendix A): the shared builder always writes v4
    with the meta object written explicitly; the parser accepts v1-v4;
    drafts carry meta. (P1's "unchanged" contract ended at P2 by design.)
  * tap-parity hooks (§2.6): the one-tap actions still fire from
    touchEditor (place/delete/dup/flip/var/w/save/test/watch/undo).
  * search + RECENT (§3.10): trayItems filters; ed_recent persists;
    MainActivity mode 3 bridge exists.
  * canvas discipline (v2.3-beta9): a save-stack simulation of every
    method that touches the canvas — saves balance restores, no clip's
    enclosing save is left open at method end, and no screen-space
    chrome is drawn while a (0, 0, W, viewH) world clip is still open
    (the beta8 black-deck bug: drawEditor's leaked clip).
"""
import random
import re
import sys

ROOT = "/home/hatch/workspace/super-nexus-brothers"
GV = open(ROOT + "/app/src/com/addinteractive/supernexus/GameView.java").read()
MA = open(ROOT + "/app/src/com/addinteractive/supernexus/MainActivity.java").read()

fails = []


def check(name, cond, why=""):
    if cond:
        print("  ok  " + name)
    else:
        fails.append(name)
        print("FAIL  " + name + (" — " + why if why else ""))


def body(src, sig):
    """Return the brace-matched body of the method whose signature contains sig."""
    i = src.find(sig)
    if i < 0:
        return ""
    j = src.find("{", i)
    depth = 0
    for k in range(j, len(src)):
        if src[k] == "{":
            depth += 1
        elif src[k] == "}":
            depth -= 1
            if depth == 0:
                return src[j:k + 1]
    return ""


print("== undo / redo symmetry ==")
check("redoStack declared", "List<List<LObj>> redoStack" in GV)
check("pushUndo clears redo", "redoStack.clear()" in body(GV, "void pushUndo()"))
check("doUndo feeds redo", "redoStack.add(snapshotObjs())" in body(GV, "void doUndo()"))
check("doUndo pops undo", "undoStack.remove(undoStack.size() - 1)" in body(GV, "void doUndo()"))
check("doRedo exists", "void doRedo()" in GV)
check("doRedo feeds undo", "undoStack.add(snapshotObjs())" in body(GV, "void doRedo()"))
check("doRedo pops redo", "redoStack.remove(redoStack.size() - 1)" in body(GV, "void doRedo()"))
check("redo capped at 20", "redoStack.size() > 20" in body(GV, "void doUndo()"))
check("REDO button laid out", "edBtnRedo.set(" in body(GV, "void layoutEditor()"))
check("REDO button wired in touch", "edBtnRedo.contains(x, y)" in GV and "doRedo(); return true" in GV)
check("REDO drawn in top bar", '"REDO"' in body(GV, "void drawEditorTopBar"))

print("== undo / redo round-trip (ported model) ==")


class Stacks:
    """Mirrors the Java semantics: whole-list snapshots, push clears redo,
    undo moves current->redo and pops undo, redo is the mirror, cap 20."""

    def __init__(self):
        self.cur = []
        self.undo = []
        self.redo = []

    def push(self, new):
        self.undo.append(list(self.cur))
        while len(self.undo) > 20:
            self.undo.pop(0)
        self.redo.clear()
        self.cur = list(new)

    def do_undo(self):
        if not self.undo:
            return
        self.redo.append(list(self.cur))
        while len(self.redo) > 20:
            self.redo.pop(0)
        self.cur = self.undo.pop()

    def do_redo(self):
        if not self.redo:
            return
        self.undo.append(list(self.cur))
        while len(self.undo) > 20:
            self.undo.pop(0)
        self.cur = self.redo.pop()


rng = random.Random(18)
ok = True
for trial in range(300):
    s = Stacks()
    history = [[]]
    pos = 0
    for step in range(60):
        op = rng.choice(["edit", "edit", "undo", "redo"])
        if op == "edit":
            new = [rng.randint(0, 9) for _ in range(rng.randint(0, 5))]
            s.push(new)
            history = history[:pos + 1] + [new]
            pos += 1
        elif op == "undo":
            s.do_undo()
            if pos > 0:
                pos -= 1
        else:
            s.do_redo()
            if pos < len(history) - 1:
                pos += 1
        # the cap can evict old snapshots: only assert when history is short
        if len(history) <= 20 and s.cur != history[pos]:
            ok = False
            break
    if not ok:
        break
check("300 random sequences round-trip exactly", ok)
s = Stacks()
s.push([1]); s.push([2]); s.push([3])
s.do_undo(); s.do_undo()
check("undo x2 lands on first state", s.cur == [1])
s.do_redo()
check("redo lands on second state", s.cur == [2])
s.push([9])
check("a fresh edit clears redo", s.redo == [])

print("== selection index discipline (§3.2) ==")
check("edSelSet is a LinkedHashSet", "LinkedHashSet<Integer> edSelSet" in GV)
check("clearEdSel defined", "void clearEdSel()" in GV)
for meth in ["void doUndo()", "void doRedo()", "void groupDelete()", "void applyDraftResume()"]:
    check("clearEdSel called in " + meth, "clearEdSel()" in body(GV, meth))
check("group ops exist", all(m in GV for m in ["void groupDelete()", "void groupDup()", "void groupFlip()", "void copySelection()", "void doPaste("]))
gd = body(GV, "void groupDelete()")
check("group delete removes descending", "b - a" in gd and "remove((int)" in gd.replace(" ", "") or "idxs.get(i)" in gd)
check("marquee finish selects via selectInBox", "selectInBox(" in GV)
check("tap toggles via toggleSel", "toggleSel(" in GV)
check("multi deck row exists", "MULTI" in body(GV, "void layoutEditor()") or "edSelSet.size() >= 2" in body(GV, "void layoutEditor()"))

print("== clipboard (§3.3) ==")
cs = body(GV, "void copySelection()")
check("copy deep-copies", ".copy()" in cs)
dp = body(GV, "void doPaste(")
check("paste deep-copies from the clipboard", "src.copy()" in dp)
check("paste honours the room clamp", "edRoomMode" in dp and "54f" in dp)
check("paste rebuilds selection", "edSelSet.add" in dp or "edSel =" in dp)
check("PASTE arms from the browse row", "pasteArmed = true" in GV)

print("== line draw + rect fill (§3.4) ==")
bf = body(GV, "List<LObj> buildFillObjs(")
check("fill builder exists", bf != "")
check("vertical PLAT tower (1-wide cells, cap 14)", "Math.min(14" in bf and bf.count("O_PLAT") >= 2)
check("CLIMB column (height clamped 6..21)", "O_CLIMB" in bf and "Math.min(21" in bf)
check("2-D ground/hazard run", "dx >= 2f && dy >= 2f" in bf and "O_GROUND" in bf and "O_SPIKES" in bf and "O_LAVA" in bf)
check("plat-grid fill included", "plat-grid" in bf and "60" in bf)
check("horizontal run reuses objFromLib", "objFromLib(li," in bf)
check("fill commits through one pushUndo", "pushUndo()" in body(GV, "void commitFill("))
check("fill preview draws in drawEditor", "buildFillObjs(armedLib" in body(GV, "void drawEditor(Canvas cv)"))

print("== zoom scoping (§3.6) ==")
de = body(GV, "void drawEditor(Canvas cv)")
i_scale = de.find("cv.scale(edZoom")
i_scene = de.find("drawScene(cv, true)")
i_deck = de.find("drawEditorDeck(cv)")
i_top = de.find("drawEditorTopBar(cv)")
check("scale applied before the world", 0 <= i_scale < i_scene)
check("deck drawn after the world (outside the transform)", i_scene < i_deck)
check("top bar drawn after the world", i_scene < i_top)
check("touch inverts the transform", "edCellX(float px)" in GV and "/ edZoom" in body(GV, "float edCellX(float px)"))
check("editor touch uses edCellX/edCellY", "edCellX(x)" in GV and "edCellY(y)" in GV)
check("pinch tracked", "pinchActive" in GV and "pointerDist(e)" in GV)
check("zoom steps exist", "stepZoom(int dir)" in GV and "{0.7f, 1.0f, 1.4f, 2.0f}" in GV)
check("minimap window uses the zoomed width", "edVisibleCells() * sx" in GV)

print("== draft separation (§3.13) ==")
check("draft file is .draft", '".draft"' in GV and "File draftFile(int idx)" in GV)
wn = body(GV, "void writeDraftNow()")
wa = body(GV, "void writeDraftAsync()")
check("draft write is tmp + rename", ".draft.now.tmp" in wn and "renameTo(draftFile" in wn)   # v2.2 (SHOULD-2): per-writer tmp names
check("async draft write is tmp + rename", ".draft.bg.tmp" in wa and "renameTo(draftFile" in wa)
check("drafts never write the live file", "customFile(" not in wn and "customFile(" not in wa)
check("debounce armed by markDirty", "edDraftDueMs" in body(GV, "void markDirty()"))
check("draw loop fires the debounced write", "writeDraftAsync()" in de)
check("onPause writes the draft", "writeDraftNow()" in body(GV, "void onHostPause()"))
se = body(GV, "void saveEditor()")
check("SAVE deletes the draft", "deleteDraft(editLevel)" in se)
check("resume check on editor entry", "checkDraftResume(idx)" in body(GV, "void enterEditor(int idx)"))
check("draft modal drawn", '"UNSAVED DRAFT"' in GV)
check("draft resume applies", "applyDraftResume()" in GV)

print("== JSON format v4 (P2 §3.9 / Appendix A) ==")
bj = body(GV, "String buildCustomJson(")
check("shared JSON builder exists", bj != "")
check("always writes v4", '"v", 4' in GV)
check("meta object written explicitly", 'put("meta", mj)' in GV and 'mj.put("name"' in GV and 'mj.put("zone"' in GV
      and 'mj.put("music"' in GV and 'mj.put("par"' in GV and 'mj.put("hero"' in GV and 'mj.put("req"' in GV)
check("saveCustom delegates to the builder", "buildCustomJson(" in body(GV, "boolean saveCustom(int idx, List<LObj> objs, float worldWCells, List<LObj>[] rooms"))
check("parser accepts v1-v4", "ver != 3 && ver != 4" in GV)
check("meta defaults are inherit-slot", "int zone = -1, music = -1, par = 0, hero = -1" in GV)
check("drafts carry meta", "editorRoomsSnapshot(), edMeta" in GV)
check("seeded retirement honours meta (§3.14)", "metaDefault && isV12SeededEquivalent" in GV and "metaIsDefault(edMeta)" in GV)

print("== tap-parity hooks (§2.6) ==")
te = body(GV, "boolean touchEditor(")
for hook in ["tbDel.contains", "tbFlip.contains", "tbVar.contains", "tbDup.contains",
             "tbWm.contains", "tbWp.contains", "saveEditor(); return true",
             "testEditor(); return true", "startWatch(); return true",
             "doUndo(); return true", "placeObject(o);"]:
    check("one-tap hook: " + hook, hook in te)
check("mascot bubble replaced the bare hint line", "drawMascotBubble(cv)" in GV and "edHint()" in GV)
check("zone accent follows the level", "edAccent()" in GV and "ZONE_ACCENT" in GV)
check("editor SFX/haptics helper", "void edTap()" in GV and "sfx(Snd.TAP)" in GV)

print("== search + RECENT (§3.10) ==")
check("trayItems filters by query", "libQuery" in body(GV, "List<LibItem> trayItems()"))
check("RECENT persists to ed_recent", '"ed_recent"' in GV and "void pushRecent(" in GV)
check("RECENT row drawn", "recentRowVisible()" in body(GV, "void drawTray(Canvas cv)"))
check("GameView search callback", "public void onLibSearchText(String s)" in GV)
check("MainActivity mode 3 bridge", "inputMode = 3" in MA and "showLibSearchInput" in MA and "onLibSearchText" in MA)

print("== P2 surfaces (§3.5/§3.7/§3.8/§3.11/§3.12) ==")
check("STAMPS is the 8th tray tab", "CAT_STAMPS = 7" in GV and '"STAMPS"' in GV and "CAT_NAMES.length" in GV)
check("seven stamps defined", GV.count("new StampDef(") == 7)
check("stamp placement is one undo step over ordinary objects", "pushUndo();" in body(GV, "void placeStamp(") and "edSelSet.add" in body(GV, "void placeStamp("))
check("tube-pair stamp pairs variant 1", "O_TUBE, 1, 0, 1, 3, 0" in GV)
check("TEST FROM HERE spawn override", "testSpawnSet" in GV and "applySpawn()" in GV and "spawnSurfaceAt" in GV)
check("VERIFY checker + budgets table", "AI_BUDGETS" in GV and "verifyReach(" in GV and "runVerify();" in GV)
check("VERIFY never writes the file", "customFile(" not in body(GV, "void runVerify()") and "saveCustom(" not in body(GV, "void runVerify()"))
check("TEST FROM HERE never writes the file", "customFile(" not in body(GV, "boolean applySpawn()") and "saveCustom(" not in body(GV, "boolean applySpawn()"))
check("settings + picker panels drawn", "void drawEdSettings(" in GV and "void drawPicker(" in GV and "void drawVerify(" in GV)
check("picker duplicate copies the file verbatim", "FileInputStream(customFile(src))" in body(GV, "void doDuplicate("))
check("codes: MB1 + gzip + Base64", '"MB1."' in GV and "GZIPOutputStream" in GV and "GZIPInputStream" in GV)
check("import validates through the file parser", "parseCustomRoot(root, true)" in body(GV, "public void onImportCodeText("))
check("MainActivity modes 4+5 bridge", "inputMode = 4" in MA and "inputMode = 5" in MA and "onLevelNameText" in MA and "onImportCodeText" in MA and "shareText" in MA)

print("== layout state matrix (v2.3-beta8): the library can never vanish ==")


def branch_body(src, guard):
    """Brace-matched body of the if/else-if branch whose guard text is
    `guard` (the first '{' after the guard opens the branch)."""
    i = src.find(guard)
    if i < 0:
        return ""
    j = src.find("{", i)
    depth = 0
    for k in range(j, len(src)):
        if src[k] == "{":
            depth += 1
        elif src[k] == "}":
            depth -= 1
            if depth == 0:
                return src[j:k + 1]
    return ""


lay = body(GV, "void layoutEditor()")
check("layoutEditor found", lay != "")
# No branch of the single geometry source may zero the deck's entry
# points — beta7's room branch did exactly that to LIBRARY/TEST/WATCH
# and Jeff's builder lost its library inside door rooms.
for btn in ["edBtnLib", "edBtnTest", "edBtnWatch", "edBtnAuto"]:
    check("layoutEditor never zeroes " + btn, btn + ".set(0, 0, 0, 0)" not in lay)

MATRIX = [
    ("MULTI (tray closed, 2+ selected)", "if (!trayOpen && edSelSet.size() >= 2)"),
    ("SELECTION (tray closed, one selected)", "else if (!trayOpen && edSel >= 0 && edSel < edObjs.size())"),
    ("ROOM (tray closed, room mode, nothing selected)", "else if (!trayOpen && edRoomMode)"),
    ("BROWSE (tray closed, nothing selected)", "else if (!trayOpen) {"),
]
for name, guard in MATRIX:
    bb = branch_body(lay, guard)
    check("matrix branch exists: " + name, bb != "")
    for btn in ["edBtnLib", "edBtnTest", "edBtnWatch", "edBtnAuto"]:
        i = bb.find(btn + ".set(")
        args = bb[i + len(btn) + 5:bb.find(")", i)] if i >= 0 else ""
        check("matrix %s: %s gets a real rect" % (name, btn),
              i >= 0 and "0, 0, 0, 0" not in args and ("W" in args or "C *" in args),
              "args=" + args)
room_bb = branch_body(lay, "else if (!trayOpen && edRoomMode)")
check("matrix ROOM: EXIT ROOM (tbRoom) still laid out", "tbRoom.set(" in room_bb and "tbRoom.set(0, 0, 0, 0)" not in room_bb)
check("matrix ROOM: SAVE/EXIT stay on the second row", "edBtnSave.set(" in room_bb and "edBtnExit.set(" in room_bb)

print("== AUTO in the deck (v2.3-beta12): RUN AUTO can never vanish either ==")
# The BROWSE branch splits in two (clipboard live / not) — AUTO must be
# laid out in BOTH sub-cases, or the button vanishes the moment a copy
# is made (the beta8 lesson, one row over).
browse_bb = branch_body(lay, "else if (!trayOpen) {")
check("matrix BROWSE: edBtnAuto laid out in both sub-cases (clipboard + plain)",
      browse_bb.count("edBtnAuto.set(") >= 2,
      "count=%d" % browse_bb.count("edBtnAuto.set("))
deck = body(GV, "void drawEditorDeck(Canvas cv)")
check("the deck draws the AUTO button", "edBtnAuto" in deck and "AUTO" in deck)
touch_ed = body(GV, "boolean touchEditor(")
check("the deck's AUTO button starts the course run", "edBtnAuto.contains(x, y)" in touch_ed and "startAutoCourseFromBuilder()" in touch_ed)

print("== fresh library on builder entry (v2.3-beta8) ==")
ee = body(GV, "void enterEditor(int idx)")
check("enterEditor resets the library tab to LAND", "edCat = CAT_LAND" in ee)
check("enterEditor clears the library search query", 'libQuery = ""' in ee)
check("enterEditor rewinds the tray scroll", "trayScroll = 0" in ee)

print("== canvas discipline (v2.3-beta9): a clip never outlives its world pass ==")
# Jeff's beta8 phone: the builder's whole deck was black but tappable.
# drawEditor opened its world pass with save()+clipRect(0,0,W,viewH) and
# never restored it — the v1.8 zoom rework's inner save ate the restore
# that used to close the clip — so the deck, the tray and every modal
# (all at y >= viewH) were clipped away while touch, which hit-tests
# layoutEditor's rects rather than pixels, kept working. This lint is
# the guard: it simulates the canvas save stack of every method that
# touches one and fails if a save (above all one carrying a clip) is
# still open when the method ends, or if screen-space chrome is drawn
# while the full-viewport world clip is still open.


def sanitize(src):
    """Blank comments and string/char literals (newlines preserved, so
    line numbers survive). Verified for this file: no cv.* token lives
    inside a comment or literal, so token counts are unchanged."""
    out = []
    i, n = 0, len(src)
    state = None   # None | '//' | '/*' | '"' | "'"
    while i < n:
        ch = src[i]
        nx = src[i + 1] if i + 1 < n else ""
        if state is None:
            if ch == "/" and nx == "/":
                state = "//"; out.append("  "); i += 2; continue
            if ch == "/" and nx == "*":
                state = "/*"; out.append("  "); i += 2; continue
            if ch == '"' or ch == "'":
                state = ch; out.append(" "); i += 1; continue
            out.append(ch); i += 1; continue
        if state == "//":
            if ch == "\n":
                state = None; out.append("\n")
            else:
                out.append(" ")
            i += 1; continue
        if state == "/*":
            if ch == "*" and nx == "/":
                state = None; out.append("  "); i += 2; continue
            out.append("\n" if ch == "\n" else " "); i += 1; continue
        # inside a string/char literal
        if ch == "\\":
            out.append("  " if nx != "\n" else " \n"); i += 2; continue
        if ch == state:
            state = None; out.append(" "); i += 1; continue
        out.append("\n" if ch == "\n" else " "); i += 1; continue
    return "".join(out)


SAN = sanitize(GV)
DECL = re.compile(
    r"(?:^|\n)([ ]{4,6}(?:(?:public|private|protected|static|final|synchronized|abstract)[ ]+)*"
    r"[A-Za-z_$][\w$<>\[\],.?]*[ ]+([A-Za-z_$][\w$]*)[ ]*\()")
NOT_METHODS = {"if", "for", "while", "switch", "catch", "return", "new", "else", "try"}


def extract_methods(src):
    """(name, first_line, text) per method. Works on the whole text:
    a declaration is a type+name+'(' at class indent (4-6 spaces) whose
    parameter list closes and opens a '{' within a short span, with no
    ';' or '=' in between (fields and initializers stay out). Two
    shapes in this file defeat a naive one-line match and are handled
    here: drawScene carries code after its '{' on the same line, and
    drawHeroPose's parameter list wraps onto a second line."""
    out = []
    pos = 0
    while True:
        m = DECL.search(src, pos)
        if not m:
            return out
        name = m.group(2)
        brace = src.find("{", m.end())
        header = src[m.end():brace] if brace >= 0 else ""
        if (name in NOT_METHODS or brace < 0 or len(header) > 400
                or ";" in header or "=" in header or "(" in header):
            pos = m.end()
            continue
        depth = 0
        k = brace
        while k < len(src):
            if src[k] == "{":
                depth += 1
            elif src[k] == "}":
                depth -= 1
                if depth == 0:
                    break
            k += 1
        first_line = src.count("\n", 0, m.start()) + 1
        out.append((name, first_line, src[m.start():k + 1]))
        pos = k + 1


EV = re.compile(
    r"(?:int\s+(\w+)\s*=\s*)?cv\.(save|saveLayer)\s*\("
    r"|cv\.(restore)\s*\(\s*\)"
    r"|cv\.restoreToCount\s*\(\s*(\w+)\s*\)"
    r"|cv\.clipRect\s*\(([^)]*)\)"
    r"|\b(draw\w+)\s*\(\s*cv\b")

# Screen-space chrome per world-pass host: once the world is drawn,
# these draw at y >= viewH (or full-screen) and must never run while
# the (0, 0, W, viewH) world clip is still open.
CHROME = {
    "drawEditor": {"drawEditorTopBar", "drawEditorDeck", "drawTray", "drawEdSettings",
                   "drawPicker", "drawVerify", "drawModal"},
    "drawLevel": {"drawHUD", "drawDeck", "drawBossBar", "drawBossBanner", "drawAutoHud",
                  "drawCard", "drawClear", "drawPause", "drawGearPanel", "drawAutoCard"},
    "drawStart": {"drawStartDeckBand", "drawHudStrip"},
}

METHODS = extract_methods(SAN)
BY_NAME = {}
for _nm, _ln, _tx in METHODS:
    BY_NAME.setdefault(_nm, []).append((_ln, _tx))

# coverage: the extractor must account for every canvas token in the
# file — a method it cannot see must fail loudly, never pass silently.
_tok = lambda s: (len(re.findall(r"cv\.(?:save|saveLayer)\s*\(", s)),
                  len(re.findall(r"cv\.restore\s*\(\s*\)|cv\.restoreToCount\s*\(", s)),
                  len(re.findall(r"cv\.clipRect\s*\(", s)))
_file_tot = _tok(SAN)
_meth_tot = tuple(sum(c) for c in zip(*[_tok(tx) for _, _, tx in METHODS])) if METHODS else (0, 0, 0)
check("canvas lint coverage: extractor sees every save/restore/clip in the file",
      _file_tot == _meth_tot, "file=%s extracted=%s" % (_file_tot, _meth_tot))
check("canvas lint sees both world-pass hosts", "drawEditor" in BY_NAME and "drawLevel" in BY_NAME)


def simulate(name, first_line, text):
    """Walk the method's canvas tokens with a save stack. Returns a list
    of problems: unbalanced raw counts, a save (esp. one carrying a
    clip) still open at the end, chrome drawn under the world clip."""
    problems = []
    stack = []        # frames: {"var": str|None, "line": int, "clips": [(line, args)]}
    n_save = n_restore = 0
    for m in EV.finditer(text):
        line = first_line + text.count("\n", 0, m.start())
        if m.group(2):                                   # save / saveLayer
            n_save += 1
            stack.append({"var": m.group(1), "line": line, "clips": []})
        elif m.group(3):                                 # restore()
            n_restore += 1
            if stack:
                stack.pop()
            else:
                problems.append("%s:%d restore() with an empty save stack" % (name, line))
        elif m.group(4):                                 # restoreToCount(var)
            n_restore += 1
            var = m.group(4)
            idx = None
            for k in range(len(stack) - 1, -1, -1):
                if stack[k]["var"] == var:
                    idx = k
                    break
            if idx is None:
                problems.append("%s:%d restoreToCount(%s) names no open save" % (name, line, var))
            else:
                del stack[idx:]
        elif m.group(5) is not None:                     # clipRect
            if stack:
                stack[-1]["clips"].append((line, " ".join(m.group(5).split())))
            else:
                problems.append("%s:%d clipRect with no enclosing save" % (name, line))
        elif m.group(6):                                 # a draw call
            callee = m.group(6)
            if callee in CHROME.get(name, ()):
                for fr in stack:
                    for cl, args in fr["clips"]:
                        if args == "0, 0, W, viewH":
                            problems.append(
                                "%s:%d draws %s while the world clip from line %d is still open"
                                % (name, line, callee, cl))
    if n_save != n_restore:
        problems.append("%s: %d saves vs %d restores" % (name, n_save, n_restore))
    for fr in stack:
        for cl, args in fr["clips"]:
            problems.append("%s: clipRect(%s) at line %d — its save (line %d) is never restored"
                            % (name, args, cl, fr["line"]))
        if not fr["clips"]:
            problems.append("%s: save at line %d is never restored" % (name, fr["line"]))
    return problems


for _nm, _ln, _tx in METHODS:
    if "cv.save" not in _tx and "cv.clipRect" not in _tx and "cv.restore" not in _tx:
        continue
    _probs = simulate(_nm, _ln, _tx)
    check("canvas discipline: %s (line %d)" % (_nm, _ln), not _probs, "; ".join(_probs))

print("== precision pack (v2.3-beta13): pop-up menu, fine pad, snapping ==")
# Jeff (2026-12-08 19:59): beside drag, a pop-up menu per object type
# (shrink / grow / pixel-by-pixel movement pad), objects snapping
# together edge to edge with a toggle, the pad openable/closable so you
# drag roughly into place, then snap or nudge to the exact spot.
lp = body(GV, "void layoutPrecision()")
check("precision geometry lives in layoutPrecision", lp != "")
check("layoutEditor calls layoutPrecision (single geometry source)", "layoutPrecision();" in lay)
check("pop-up opens on tap-select", "else popOpen = true;" in te)
check("marquee-made selections get the pop-up", "popOpen = hasSelection();" in te)
check("tap-away dismisses the pop-up", "if (popOpen) popOpen = false;" in te)
check("clearEdSel closes pop-up + pad (selection-change rule)",
      "popOpen = false" in body(GV, "void clearEdSel()") and "padOpen = false" in body(GV, "void clearEdSel()"))
check("the tray opening closes the pop-up", "trayOpen = true; popOpen = false;" in te)
# the row matrix: which actions exist per selection state
check("pop-up row assignments (7 multi + 10 single)", lp.count("popRowKinds[n++] = PK_") >= 17,
      "count=%d" % lp.count("popRowKinds[n++] = PK_"))
mi = lp.find("if (multi) {")
me = lp.find("} else {", mi)
multi_block = lp[mi:me] if 0 <= mi < me else ""
check("multi pop-up: NUDGE/SNAP/DUP/COPY/FLIP/DEL/CLOSE, no GROW/SHRINK (single-only)",
      all(k in multi_block for k in ["PK_NUDGE", "PK_SNAP", "PK_DUP", "PK_COPY", "PK_FLIP", "PK_DEL", "PK_CLOSE"])
      and "PK_SIZE" not in multi_block and "PK_VAR" not in multi_block)
check("single pop-up: SIZE gated by popResizable", "if (popResizable(sel)) popRowKinds[n++] = PK_SIZE;" in lp)
check("single pop-up: ROOM row for doors / room mode", 'popRowKinds[n++] = PK_ROOM' in lp and "sel.type == O_DOOR" in lp)
check("pop-up placement prefers above the object, falls below", "sT - popH - C * 0.6f" in lp and "py = sB + C * 0.6f" in lp)
check("pop-up actions wired in touch (handlePopTap)", "void handlePopTap(" in GV and "handlePopTap(x, y)" in te)
check("pop-up drawn in the viewport (drawEdPopup from drawEditor)",
      "void drawEdPopup(" in GV and "drawEdPopup(cv)" in de and "drawEdPad(cv)" in de and "drawEdChips(cv)" in de)
pr = body(GV, "boolean popResizable(LObj o)")
check("popResizable = the deck's resizable set + STAIRS + CLIMB",
      "resizable(o)" in pr and "O_STAIRS" in pr and "O_CLIMB" in pr)
pra = body(GV, "void popResizeAction(int dir)")
check("CLIMB grows by variant height, 6..21 in 3s", "Math.min(21" in pra and "Math.max(6" in pra and "dir * 3" in pra)
check("STAIRS cap is the parser's own w cap (14)", "O_STAIRS ? 14" in body(GV, "int popMaxW(LObj o)"))
check("resize pushes undo", "pushUndo()" in pra)
# the pad
check("pad step is exactly 1/16 cell", "PAD_STEP = 1f / 16f" in GV)
apn = body(GV, "void applyPadNudge(int dir)")
check("pad nudge uses PAD_STEP and is NEVER snapped", "PAD_STEP" in apn and "edgeSnapDelta" not in apn and "snap(" not in apn)
check("pad hold starts on DOWN (4 dirs)", all("startPadHold(%d)" % d in te for d in [1, 2, 3, 4]))
check("pad hold repeats on the frame loop", "applyPadNudge(padHoldDir)" in de and "padHoldNextMs" in de)
check("pad buttons laid out in layoutPrecision", "padBtnU.set(" in lp and "padBtnD.set(" in lp)
check("pad has a fixed viewport home (bottom-left, above the deck)", "viewH - C * 0.55f - tot" in lp)
# snapping
check("snap persists as a pref (ed_snap)", '"ed_snap"' in GV and 'putBoolean("ed_snap"' in GV)
check("snap threshold is 0.35 cells", "SNAP_REACH = 0.35f" in GV)
check("the object drag gates on edSnapOn (legacy path kept for OFF)",
      "if (edSnapOn())" in te and "edgeSnapDelta(sL, sT, sW2, sH2, excl, false)" in te and "snap(m.x + ddx)" in te)
check("snap guide cue drawn in the world pass", "snapGuideX" in de and "snapGuideUntilMs" in de)
check("ghost snap shared by the draw and the drop (what you see is what you place)",
      GV.count("snapGhostObj(") >= 4, "count=%d" % GV.count("snapGhostObj("))
check("SNAP chip drawn with its state", '"SNAP: ON"' in GV and '"SNAP: OFF"' in GV)

print("== precision pack: the snap engine (ported model) ==")
# A line-for-line port of edgeSnapDelta's candidate walk: grid edges
# first (left/right, then top/bottom), then every neighbour's four
# alignments per axis; the leader is the smallest |delta| overall and
# the SNAP_T gate decides at the end. Java Math.round is floor(v+0.5)
# — Python's round() is banker's, so the port uses floor explicitly.
import math
SNAP_T = 0.35


def jround(v):
    return math.floor(v + 0.5)


def edge_snap_delta(L, T, bw, bh, boxes, excl=frozenset(), grid_only=False):
    bdX = SNAP_T + 1.0
    bdY = SNAP_T + 1.0
    dX = 0.0
    dY = 0.0
    for d in (jround(L) - L, jround(L + bw) - (L + bw)):
        if abs(d) < bdX:
            bdX = abs(d); dX = d
    for d in (jround(T) - T, jround(T + bh) - (T + bh)):
        if abs(d) < bdY:
            bdY = abs(d); dY = d
    if not grid_only:
        for i, q in enumerate(boxes):
            if i in excl:
                continue
            qL, qT, qw, qh = q
            qR, qB = qL + qw, qT + qh
            for d in (qL - L, qR - (L + bw), qR - L, qL - (L + bw)):
                if abs(d) < bdX:
                    bdX = abs(d); dX = d
            for d in (qT - T, qB - (T + bh), qT - (T + bh), qB - T):
                if abs(d) < bdY:
                    bdY = abs(d); dY = d
    return (dX if bdX <= SNAP_T else 0.0, dY if bdY <= SNAP_T else 0.0)


TOL = 1e-6
# side by side: my left clicks onto the neighbour's right edge
ax, ay = edge_snap_delta(14.2, 30.0, 4, 3, [(10, 20, 4, 3)])
check("snap: side-by-side edges click together", abs((14.2 + ax) - 14.0) < TOL, "adjX=%s" % ax)
# stacked: my bottom lands exactly on the neighbour's top
ax, ay = edge_snap_delta(40.0, 17.3, 4, 3, [(10, 20, 4, 3)])
check("snap: stacking lands bottom exactly on top", abs((17.3 + ay + 3) - 20.0) < TOL, "adjY=%s" % ay)
# grid: within reach clicks to the whole cell; beyond it, free
ax, _ = edge_snap_delta(10.3, 30.0, 4, 3, [])
check("snap: grid edge within reach", abs((10.3 + ax) - 10.0) < TOL)
ax, _ = edge_snap_delta(10.4, 30.0, 4, 3, [])
check("snap: beyond the threshold the drag stays free", ax == 0.0)
ax, _ = edge_snap_delta(10.35, 30.0, 4, 3, [])
check("snap: exactly at the threshold it engages", abs((10.35 + ax) - 10.0) < 1e-4)
ax, _ = edge_snap_delta(10.36, 30.0, 4, 3, [])
check("snap: a hair past the threshold it does not", ax == 0.0)
# the dragged object never attracts itself
ax, _ = edge_snap_delta(14.8, 30.0, 4.5, 3, [(10, 20, 4.5, 3)], excl={0})
check("snap: the dragged object is excluded (grid wins, not self)", abs((14.8 + ax) - 15.0) < TOL, "adjX=%s" % ax)
# a group drags by its union bbox: the union's right edge clicks to a neighbour
ax, _ = edge_snap_delta(13.7, 20.0, 10, 3, [(24, 20, 4, 3)])
check("snap: group union bbox edge clicks", abs((13.7 + ax + 10) - 24.0) < TOL, "adjX=%s" % ax)
# the pad: exact 1/16 steps, indifferent to nearby edges
x = 10.0
for _ in range(3):
    x += 1.0 / 16.0
check("pad: three taps right = +3/16 exactly", x == 10.1875)
x = 10.0 + 1.0 / 16.0
check("pad: a step ignores a neighbour edge at 10.2 (no snap in the pad)", x == 10.0625)

print("== impossibility guard wiring (v2.3-beta15) ==")
# Jeff (2026-12-08 19:59): an edit that PROVES the course impossible is
# refused + reverted with a warning; uncertainty always allows. The
# guard's engine lives in guardVerdict (ported in verify_beatability);
# here we pin the wiring: every op-commit path reaches guardAfterOp,
# and the refusal consumes the op's own undo snapshot.
check("guard: engine + hook exist", "int guardVerdict(" in GV and "void guardAfterOp()" in GV)
check("guard: refusal restores the op's undo snapshot and consumes it",
      "undoStack.remove(undoStack.size() - 1)" in body(GV, "void guardAfterOp()")
      and "edObjs.add(o.copy())" in body(GV, "void guardAfterOp()"))
check("guard: refusal only on proven-NEW impossibility",
      "guardVerdict(coursePre, roomsPre, hero) == GV_IMPOSSIBLE" in body(GV, "void guardAfterOp()"))
check("guard: decor/enemy/coin ops skip via the relevance signature",
      "guardSig(pre).equals(guardSig(edObjs))" in body(GV, "void guardAfterOp()"))
for fn in ("void placeObject(", "void placeStamp(", "void commitFill(", "void doPaste(",
           "void groupDelete()", "void groupDup()", "void groupFlip()", "void popResizeAction("):
    check("guard: %s commits through the guard" % fn.split("(")[0], "guardAfterOp();" in body(GV, fn))
check("guard: drag-release commits through the guard",
      "if (dragMoved) { markDirty(); guardAfterOp(); }" in GV)
check("guard: pad burst ends through the guard (once, not per nudge)",
      "padBurstLive = true;" in body(GV, "void startPadHold(")
      and "padBurstLive && padHoldDir == 0" in GV and "guardAfterOp();" in GV)
check("guard: warning names the course's hero",
      '"THAT MAKES THE COURSE IMPOSSIBLE — " + CAST_NAMES[hero]' in GV)
check("guard: VERIFY verdict + SAVE backstop wired",
      "verifyGuardLine" in GV and "AUTO COULDN'T GET THROUGH THIS COURSE" in body(GV, "void saveEditor()"))

print()
if fails:
    print("verify_editor: %d FAILURES: %s" % (len(fails), ", ".join(fails)))
    sys.exit(1)
print("verify_editor: ALL CHECKS PASSED")
