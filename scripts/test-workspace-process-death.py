"""Exercise retained workspace restoration on a dedicated Android test device.

Install the debug APK first. The script starts a fresh app task and uses
temporary PDFs in the debug app's cache. Set ANDROID_SERIAL to pick a device.
"""

import re
import shlex
import subprocess
import time
import uuid
import xml.etree.ElementTree as ET

PACKAGE = "org.codeforgelabs.pdfworkspace"
COMPONENT = f"{PACKAGE}/.MainActivity"
TAB_COUNT = 50


def adb(*args, data=None, check=True):
    return subprocess.run(
        ["adb", *map(str, args)],
        input=data,
        capture_output=True,
        check=check,
        timeout=30,
    )


def shell(*args):
    return adb("shell", shlex.join(map(str, args))).stdout.decode("utf-8").strip()


def wait_for(description, read, ready=bool, seconds=30):
    until = time.monotonic() + seconds
    while time.monotonic() < until:
        result = read()
        if ready(result):
            return result
        time.sleep(0.25)
    raise AssertionError(f"Timed out waiting for {description}")


def four_page_pdf():
    objects = [
        "<< /Type /Catalog /Pages 2 0 R >>",
        "<< /Type /Pages /Count 4 /Kids [3 0 R 4 0 R 5 0 R 6 0 R] >>",
        *["<< /Type /Page /Parent 2 0 R /MediaBox [0 0 400 600] >>"] * 4,
    ]
    document = "%PDF-1.4\n"
    offsets = []
    for index, content in enumerate(objects, 1):
        offsets.append(len(document))
        document += f"{index} 0 obj\n{content}\nendobj\n"
    xref = len(document)
    document += f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n"
    document += "".join(f"{offset:010} 00000 n \n" for offset in offsets)
    document += f"trailer\n<< /Size {len(objects) + 1} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n"
    return document.encode("ascii")


def bounds(node):
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    return left, top, right, bottom


def tap(node):
    left, top, right, bottom = bounds(node)
    shell("input", "tap", (left + right) // 2, (top + bottom) // 2)


def tab_name(index):
    return f"{index:02}.pdf"


class WorkspaceUi:
    def __init__(self, dump_path):
        self.dump_path = dump_path

    def nodes(self):
        output = shell("uiautomator", "dump", self.dump_path)
        if "dumped" not in output:
            return []
        document = adb("exec-out", "cat", self.dump_path).stdout
        return list(ET.fromstring(document).iter("node"))

    def node(self, label):
        return wait_for(
            label,
            lambda: next((node for node in self.nodes() if node.get("text") == label), None),
            lambda node: node is not None,
        )

    def require_reader(self, index, page, zoom):
        expected_text = {f"Page {page} of 4", f"{zoom}%"}

        def matches_reader():
            nodes = self.nodes()
            back = next((node for node in nodes if node.get("text") == "Back"), None)
            if back is None:
                return False
            _, top, _, bottom = bounds(back)
            has_title = any(
                top <= (bounds(node)[1] + bounds(node)[3]) // 2 <= bottom
                for node in nodes if node.get("text") == tab_name(index)
            )
            return has_title and expected_text <= {node.get("text") for node in nodes} and any(
                node.get("content-desc") == f"PDF page {page}" for node in nodes
            )

        wait_for(f"{tab_name(index)} rendered at page {page} and {zoom}%", matches_reader)

    def go_to_page(self, page):
        tap(self.node("Go"))
        field = wait_for(
            "Go to page field",
            lambda: next(
                (node for node in self.nodes() if node.get("class") == "android.widget.EditText"), None
            ),
            lambda node: node is not None,
        )
        tap(field)
        shell("input", "keyevent", "KEYCODE_MOVE_END", "KEYCODE_DEL")
        shell("input", "text", str(page))
        shell("input", "keyevent", "KEYCODE_BACK")
        # The dialog's Go button and the reader toolbar both use the same label.
        tap(self.node("Go"))
        self.node(f"Page {page} of 4")

    def tab_strip(self):
        nodes = wait_for("the tab strip", self.nodes)
        close_buttons = [
            node for node in nodes if re.fullmatch(r"Close \d{2}\.pdf", node.get("content-desc", ""))
        ]
        if not close_buttons:
            raise AssertionError("The workspace does not expose its visible tab close controls")
        _, top, _, bottom = bounds(close_buttons[0])
        row = next(
            node for node in nodes if node.get("scrollable") == "true"
            and bounds(node)[1] <= top and bounds(node)[3] >= bottom
        )
        return nodes, sorted(close_buttons, key=lambda node: bounds(node)[0]), bounds(row)

    def scroll_tabs(self, rectangle, toward_end):
        left, top, right, bottom = rectangle
        span = right - left
        start, end = left + span // 5, right - span // 5
        if toward_end:
            start, end = end, start
        y = (top + bottom) // 2
        shell("input", "swipe", start, y, end, y, 500)

    def tap_tab(self, index, close=False):
        for _ in range(TAB_COUNT):
            nodes, buttons, rectangle = self.tab_strip()
            label = tab_name(index)
            if close:
                target = next((node for node in buttons if node.get("content-desc") == f"Close {label}"), None)
            else:
                _, top, _, bottom = rectangle
                target = next(
                    (node for node in nodes if node.get("text") == label and top <= bounds(node)[1] < bottom),
                    None,
                )
            if target is not None:
                tap(target)
                return
            first_index = int(buttons[0].get("content-desc").split()[1][:2])
            self.scroll_tabs(rectangle, toward_end=index > first_index)
        raise AssertionError(f"Could not reach tab {index:02}")

    def require_tab_order(self, expected):
        observed = []
        previous_window = None
        for _ in range(TAB_COUNT):
            _, buttons, rectangle = self.tab_strip()
            visible = [node.get("content-desc").removeprefix("Close ") for node in buttons]
            overlap = next(
                (count for count in range(min(len(observed), len(visible)), 0, -1)
                 if observed[-count:] == visible[:count]),
                0,
            )
            observed.extend(visible[overlap:])
            if observed != expected[:len(observed)]:
                raise AssertionError(f"Unexpected restored tab order: {observed}")
            if observed == expected and visible == previous_window:
                return
            previous_window = visible
            self.scroll_tabs(rectangle, toward_end=True)
        raise AssertionError(f"Expected {len(expected)} restored tabs, saw {len(observed)}: {observed}")


def process_ids():
    result = adb("shell", "pidof", PACKAGE, check=False)
    if result.returncode == 1:
        return set()
    result.check_returncode()
    return set(result.stdout.decode("ascii").split())


def foreground_task():
    activities = shell("dumpsys", "activity", "activities")
    active = re.search(fr"topResumedActivity=.*{re.escape(PACKAGE)}/[^\s]+ t(\d+)", activities)
    return active.group(1) if active else None


def start_activity(*args):
    output = shell("am", "start", "-W", "-n", COMPONENT, *args)
    if "Error:" in output or "Exception" in output:
        raise RuntimeError(output)


def main():
    if adb("get-state").stdout.strip() != b"device":
        raise RuntimeError("Connect an Android emulator or dedicated test device")
    app_directory = shell("run-as", PACKAGE, "pwd")
    if not app_directory.startswith("/data/"):
        raise RuntimeError("Install the debug APK before running this test")

    fixture_dir = f"cache/workspace-restore-{uuid.uuid4().hex}"
    dump_path = f"/data/local/tmp/workspace-restore-{uuid.uuid4().hex}.xml"
    ui = WorkspaceUi(dump_path)
    files = [f"{fixture_dir}/{tab_name(index)}" for index in range(1, TAB_COUNT + 1)]
    shell("run-as", PACKAGE, "mkdir", fixture_dir)
    try:
        command = shlex.join(["run-as", PACKAGE, "sh", "-c", "cat > " + shlex.quote(files[0])])
        adb("exec-in", command, data=four_page_pdf())
        for filename in files[1:]:
            shell("run-as", PACKAGE, "cp", files[0], filename)

        shell("am", "force-stop", PACKAGE)
        for filename in files:
            start_activity("-a", "android.intent.action.VIEW", "-t", "application/pdf",
                           "-d", f"file://{app_directory}/{filename}")
        ui.require_reader(50, page=1, zoom=100)
        print("Opened 50 synthetic PDF tabs.", flush=True)

        ui.tap_tab(1)
        ui.go_to_page(2)
        tap(ui.node("+"))
        ui.require_reader(1, page=2, zoom=125)
        ui.tap_tab(2)
        ui.go_to_page(3)
        tap(ui.node("+"))
        tap(ui.node("+"))
        ui.tap_tab(3, close=True)
        ui.tap_tab(4, close=True)
        ui.require_reader(2, page=3, zoom=150)

        original = process_ids()
        task = foreground_task()
        if not original or task is None:
            raise AssertionError("Could not identify the original app process and task")
        shell("input", "keyevent", "KEYCODE_HOME")
        wait_for("the app to leave the foreground", foreground_task, lambda active: active is None)
        # am kill only targets background processes without relevant state transitions in progress.
        def terminate_background_process():
            shell("am", "kill", PACKAGE)
            return process_ids()

        wait_for("the original process to exit", terminate_background_process, lambda ids: not ids & original)
        start_activity("--activity-launched-from-history", "-a", "android.intent.action.MAIN")
        if foreground_task() != task or not process_ids() or original & process_ids():
            raise AssertionError("Expected the retained task to reopen in a different app process")

        ui.require_reader(2, page=3, zoom=150)
        ui.tap_tab(1)
        ui.require_reader(1, page=2, zoom=125)
        ui.require_tab_order([tab_name(index) for index in range(1, TAB_COUNT + 1) if index not in (3, 4)])
        print("PASS. The retained task restored 48 tabs in order and both reading positions in a new process.",
              flush=True)
    finally:
        shell("am", "force-stop", PACKAGE)
        shell("run-as", PACKAGE, "rm", "-f", *files)
        shell("run-as", PACKAGE, "rmdir", fixture_dir)
        shell("rm", "-f", dump_path)


if __name__ == "__main__":
    main()
