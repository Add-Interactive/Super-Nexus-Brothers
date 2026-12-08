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
for btn in ["edBtnLib", "edBtnTest", "edBtnWatch"]:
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
    for btn in ["edBtnLib", "edBtnTest", "edBtnWatch"]:
        i = bb.find(btn + ".set(")
        args = bb[i + len(btn) + 5:bb.find(")", i)] if i >= 0 else ""
        check("matrix %s: %s gets a real rect" % (name, btn),
              i >= 0 and "0, 0, 0, 0" not in args and ("W" in args or "C *" in args),
              "args=" + args)
room_bb = branch_body(lay, "else if (!trayOpen && edRoomMode)")
check("matrix ROOM: EXIT ROOM (tbRoom) still laid out", "tbRoom.set(" in room_bb and "tbRoom.set(0, 0, 0, 0)" not in room_bb)
check("matrix ROOM: SAVE/EXIT stay on the second row", "edBtnSave.set(" in room_bb and "edBtnExit.set(" in room_bb)

print("== fresh library on builder entry (v2.3-beta8) ==")
ee = body(GV, "void enterEditor(int idx)")
check("enterEditor resets the library tab to LAND", "edCat = CAT_LAND" in ee)
check("enterEditor clears the library search query", 'libQuery = ""' in ee)
check("enterEditor rewinds the tray scroll", "trayScroll = 0" in ee)

print()
if fails:
    print("verify_editor: %d FAILURES: %s" % (len(fails), ", ".join(fails)))
    sys.exit(1)
print("verify_editor: ALL CHECKS PASSED")
