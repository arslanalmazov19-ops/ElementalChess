"""Render the Capstone guide and editable presentation from verified screenshot captures.

Run with Python, Pillow, ReportLab and python-pptx. Supply the FX design and
M4 smoke output directories. An optional installer capture can be supplied.
"""

import argparse
from pathlib import Path
from tempfile import TemporaryDirectory

from PIL import Image
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.util import Inches, Pt
from reportlab.lib.colors import HexColor
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.utils import ImageReader
from reportlab.pdfgen import canvas
from reportlab.platypus import Paragraph


GUIDE = [
    ("Install ElementalChess", "install", [
        ("Get the Windows package", "Download ElementalChess-1.0.2.exe from the JPMS patch release. The original academic installer remains available under v1.0.0."),
        ("Run the installer", "Open the EXE, choose the installation folder and finish setup. Open ElementalChess from Start or the desktop shortcut. Java is included. To upgrade from v1.0.1, close the game, back up your profile and run the new EXE."),
        ("Uninstall", "Open Settings > Apps > Installed apps, select ElementalChess and choose Uninstall. Back up your profile first. The profile is stored separately under %USERPROFILE%\\.elementalchess."),
    ]),
    ("Create an account and sign in", "setup", [
        ("First launch", "Enter a username and a password with at least eight characters. Enter the same password again and select Create account. Then sign in."),
        ("Sign in and sign out", "Use the same local username and password. Five failed attempts trigger a 30-second lockout. To sign out, select your username in the upper-right corner and choose Log out."),
        ("Forgot your password?", "You need the account password to open its private archive fields. A backup lets you recover the data after storage loss. It does not recover a forgotten password."),
    ]),
    ("Play Classic or Elemental Chess", "elemental", [
        ("Classic Chess", "Choose Classic Chess directly from the main menu. Select or drag a piece to a legal square. The history records committed moves. Right-click marks a square or right-drag draws an arrow. Press Esc to clear marks."),
        ("Elemental Chess", "Select a piece to view its ability, mana cost and cooldown. Press Q or click Cast Ability, then choose the targets. Press Q again or Esc to cancel before committing. Both sides start with 2 mana and can hold up to 6."),
        ("Finish the match", "Use the side panel to offer a draw or resign. The result screen offers a rematch, the main menu, Settings and Save to Archive."),
    ]),
    ("Make the board yours", "themes", [
        ("Choose a language", "From Main Menu or the result screen, open Settings. General contains the language choice and the move preview."),
        ("Legal move dots", "Toggle Show legal move dots and review the preview before applying. The dots help identify legal destination squares."),
        ("Six board themes", "Open Themes and select a preview. Apply saves your choices. Back leaves unapplied choices behind. Reset to Default fills the form with the original defaults."),
    ]),
    ("Build a game archive", "archive", [
        ("Save", "After a match ends, choose Save to Archive. Enter a title up to 120 characters. Private notes and private analysis are optional. Select Save."),
        ("Review and find matches", "Choose Game Archive from the main menu. Search by title or narrow by mode, result, or inclusive date range. Select a match, choose Open / Edit, then open Moves for the actual action history."),
        ("Edit and delete", "Update the title or private fields and save. To remove a match, select Delete and confirm. The report counts all games in your archive, including those outside the current filter."),
    ]),
    ("Back up and restore", "backup", [
        ("Create a copy", "From the main menu, open Settings > Data and select Backup Database. Pick a destination. Confirm replacement if the chosen file already exists."),
        ("Restore", "In Settings > Data, select Restore Database and pick an ElementalChess backup. Confirm replacement. The app returns to Log in. Use the credentials from the backup. Both Data actions run immediately."),
        ("What the copy contains", "The backup includes the account and saved matches. Notes and analysis stay encrypted. To test a copy, save an example match, back up, delete the example, restore, and sign in to find it again."),
    ]),
    ("Troubleshooting", "login", [
        ("The account form rejects me", "Check your spelling, Caps Lock and keyboard language. If the lockout indicator is visible, wait for it to expire."),
        ("A profile will not open", "Close any other copy of ElementalChess, then relaunch. If a backup fails, choose a writable folder and a different filename. If restore fails, close the backup in other programs and check that it was created by this version."),
        ("Patterns look small on screen", "Enlarge the window or use Windows Display scaling. Themes and General have their own preview areas. Keep a separate copy of important backups before replacing a profile."),
    ]),
]


SLIDES = [
    ("ElementalChess", "Offline desktop chess with a private match archive",
     ("Capstone M4", "Java 25 · JavaFX 25 · SQLite"), "menu",
     "0:35. Explain the original goal: two people share one computer. Point out the two game buttons, the Archive and Settings row, and the username menu."),
    ("Two modes, one board", "Classic play and Elemental spells build on the same rules engine.",
     ("Classic follows standard chess rules.", "Elemental adds mana, spells and timed effects.",
      "The two-language interface offers six board themes."), "elemental",
     "0:55. Open Elemental Chess. Point out the turn, move history and mana. Select the e2 pawn and explain Fire Dash."),
    ("From FXML to the database", "Two named Java modules separate chess rules from the desktop app.",
     ("The engine exports only its API and immutable models.", "The app opens controllers and custom views to JavaFX FXML.",
      "SQLite supplies a JDBC driver. Database work runs off the UI thread."), None,
     "1:00. Open the two module-info.java files. Explain the engine exports and qualified FXML opens. Show how the app reads SQLite through its JDBC provider without putting SQL in GameController."),
    ("The archive links games and moves", "A LEFT JOIN keeps completed matches with zero moves in the table.",
     ("users → games → moves", "games owns the date, mode, result and editable private fields.",
      "moves records a deterministic order and full action details."), "archive",
     "1:10. Demonstrate a short finished match or select a prepared demo match. Open Moves. Explain that a resign-without-moves game has zero match actions."),
    ("Two private fields use AES-GCM", "Password verification and private-field encryption use separate salts.",
     ("PBKDF2-HMAC-SHA-256 with 600,000 iterations.", "The session holds the AES key in memory.",
      "Each encrypted value has a new IV and a field binding."), "setup",
     "1:10. Point to PasswordHash and PrivateFields. Explain password verification and the fifth-failure lockout. Open the username menu to show where Log out clears access."),
    ("Backup and restore are user actions", "SQLite snapshots preserve the account and encrypted fields.",
     ("Open Settings > Data and choose Backup Database.", "Confirm before replacing the current profile.",
      "Restore returns to login with the backup’s credentials."), "backup",
     "1:15. Use the installed app. Back up from Settings > Data, delete the demo match, return to Data to restore, and log in. Show the same row is present again."),
    ("The Windows package bundles Java", "jpackage links the application, JavaFX and SQLite into the runtime.",
     ("The JPMS patch installer is v1.0.2.", "The original M4 installer is v1.0.0.",
      "The isolated Windows run checks fresh install, upgrade and uninstall."), None,
     "0:55. Show the original release and the v1.0.2 EXE and checksum. Show the packaging script and explain how the v1.0.1 upgrade retains the account and archive in the user profile."),
    ("AI changes were checked in the app", "The AI log records the prompts, changes and evidence.",
     ("Widened the Archive button after inspecting the first render.",
      "Made the maximized-window check independent of display size.",
      "Rebuilt the installer with the missing Java scripting module."), None,
     "0:55. Explain how a snapshot revealed the truncated Archive label and how the test now checks the full text. Explain why testing maximization depends on the monitor. Describe the initial installed FXML failure and what you personally verified. Source: AI_LOG.md."),
    ("Live demo and questions", "Finish a match, inspect it, and recover it from a backup.",
     ("Show results, filters, private fields and aggregate counts.",
      "Find the prepared statement, session cleanup and backup code.",
      "Explain the limits of recovery after a forgotten password."), "restored",
     "2:05. Revisit the restored match. Extend archive search to match the ISO date in a scratch branch. Keep the owner condition, reuse the bound search parameter, and show the targeted test and the result in the Archive."),
]


def paragraph(pdf, content, x, top, width, size=12, color="#231B33", bold=False, leading=None):
    style = ParagraphStyle("text", fontName="Helvetica-Bold" if bold else "Helvetica",
                           fontSize=size, leading=leading or size * 1.3, textColor=HexColor(color))
    block = Paragraph(content, style)
    _, height = block.wrap(width, 800)
    block.drawOn(pdf, x, top - height)
    return top - height


def pdf_image(pdf, path, x, y, width, height):
    pdf.drawImage(ImageReader(str(path)), x, y, width=width, height=height,
                  preserveAspectRatio=True, anchor="c")


def guide(out, images):
    pdf = canvas.Canvas(str(out / "ElementalChess-User-Guide.pdf"), pagesize=(612, 792))
    pdf.setTitle("ElementalChess — User Guide")
    for page, (heading, image, sections) in enumerate(GUIDE, 1):
        pdf.setFillColor(HexColor("#21172E"))
        pdf.rect(0, 650, 612, 142, fill=True, stroke=False)
        paragraph(pdf, "ELEMENTALCHESS  /  WINDOWS USER GUIDE", 46, 752, 520, 11, "#E2C7FF", True)
        paragraph(pdf, heading, 46, 718, 520, 28, "#FFFFFF", True)
        pdf.setFillColor(HexColor("#F3EDF9"))
        pdf.roundRect(46, 338, 520, 292, 8, fill=True, stroke=False)
        pdf_image(pdf, images[image], 46, 338, 520, 292)
        y = 311
        for label, body in sections:
            y = paragraph(pdf, label, 48, y, 510, 13, "#523773", True) - 4
            y = paragraph(pdf, body, 48, y, 510, 11.5) - 13
        if image == "setup":
            pdf_image(pdf, images["account-detail"], 48, y - 64, 144, 62)
            y -= 65
        if y < 45:
            raise ValueError(f"Guide content overflow on page {page}: {y}")
        paragraph(pdf, f"ElementalChess v1.0.2  /  {page} of {len(GUIDE)}", 48, 35, 516, 9, "#604C6C")
        pdf.showPage()
    pdf.save()


def deck_pdf(out, images):
    pdf = canvas.Canvas(str(out / "ElementalChess-Capstone.pdf"), pagesize=(960, 540))
    pdf.setTitle("ElementalChess — Capstone M4")
    for index, (title, lead, points, visual, _) in enumerate(SLIDES):
        pdf.setFillColor(HexColor("#21172E"))
        pdf.rect(0, 0, 960, 540, fill=True, stroke=False)
        paragraph(pdf, title, 55, 485, 850, 35, "#FFFFFF", True)
        paragraph(pdf, lead, 56, 423, 846, 17, "#E2C7FF")
        width = 320 if visual else 824
        y = 343
        for point in points:
            y = paragraph(pdf, point, 57, y, width, 19 if visual else 23, "#F8F1FF") - 27
        if visual:
            pdf_image(pdf, images[visual], 409, 89, 503, 284)
        if index:
            paragraph(pdf, f"{index + 1}", 55, 37, 85, 10, "#DBC5EE")
        pdf.showPage()
    pdf.save()


def text_box(slide, text, x, y, width, height, size, color, bold=False):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(width), Inches(height))
    frame = box.text_frame
    frame.word_wrap = True
    frame.margin_left = frame.margin_right = Pt(0)
    frame.margin_top = frame.margin_bottom = Pt(0)
    for index, value in enumerate(text.split("\n")):
        item = frame.paragraphs[0] if index == 0 else frame.add_paragraph()
        run = item.add_run()
        run.text = value
        run.font.name = "Aptos"
        run.font.size = Pt(size)
        run.font.bold = bold
        run.font.color.rgb = RGBColor.from_string(color)
        item.space_after = Pt(17)
    return box


def deck_pptx(out, images):
    deck = Presentation()
    deck.slide_width = Inches(13 + 1 / 3)
    deck.slide_height = Inches(7.5)
    deck.core_properties.title = "ElementalChess — Capstone M4"
    for index, (title, lead, points, visual, notes) in enumerate(SLIDES):
        slide = deck.slides.add_slide(deck.slide_layouts[6])
        slide.background.fill.solid()
        slide.background.fill.fore_color.rgb = RGBColor.from_string("21172E")
        text_box(slide, title, .76, .78, 11.8, .66, 35, "FFFFFF", True)
        text_box(slide, lead, .78, 1.62, 11.8, .62, 17, "E2C7FF")
        text_box(slide, "\n".join(points), .8, 2.73, 4.45 if visual else 11.3, 3.55,
                 19 if visual else 23, "F8F1FF")
        if visual:
            with Image.open(images[visual]) as capture:
                ratio = capture.width / capture.height
            width = min(6.99, 3.94 * ratio)
            height = width / ratio
            slide.shapes.add_picture(str(images[visual]), Inches(5.68 + (6.99 - width) / 2),
                                     Inches(2.35 + (3.94 - height) / 2), width=Inches(width))
        if index:
            text_box(slide, str(index + 1), .78, 7.05, .5, .25, 10, "DBC5EE")
        slide.notes_slide.notes_text_frame.text = notes
    deck.save(out / "ElementalChess-Capstone.pptx")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--design", type=Path, required=True)
    parser.add_argument("--smoke", type=Path, required=True)
    parser.add_argument("--installer-shot", type=Path)
    parser.add_argument("--out", type=Path, default=Path(__file__).parent)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    shots = args.out / "screenshots"
    shots.mkdir(exist_ok=True)
    inputs = {
        "menu": args.design / "menu-en.png",
        "account": args.design / "account-en.png",
        "general": args.design / "settings-general-en.png",
        "classic": args.design / "classic-1600x900.png",
        "setup": args.smoke / "01-create-account.png",
        "login": args.smoke / "11-login-after-restore.png",
        "elemental": args.design / "elemental-selected-minimum.png",
        "themes": args.design / "settings-themes-en.png",
        "archive": args.smoke / "07-game-archive.png",
        "backup": args.smoke / "09-backup-and-restore.png",
        "restored": args.smoke / "12-restored-archive.png",
        "install": args.installer_shot or args.smoke / "02-log-in.png",
    }
    published = {"menu", "account", "general", "classic", "elemental", "themes", "archive", "backup"}
    with TemporaryDirectory() as temporary:
        images = {}
        for key, source in inputs.items():
            image = (shots if key in published else Path(temporary)) / f"{key}.jpg"
            with Image.open(source) as capture:
                capture.convert("RGB").save(image, quality=90, optimize=True)
            images[key] = image
        images["account-detail"] = Path(temporary) / "account-detail.jpg"
        with Image.open(inputs["account"]) as capture:
            capture.crop((capture.width - 300, 0, capture.width, 140)).convert("RGB").save(
                images["account-detail"], quality=92)
        guide(args.out, images)
        deck_pdf(args.out, images)
        deck_pptx(args.out, images)


if __name__ == "__main__":
    main()
