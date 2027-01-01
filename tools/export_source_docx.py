"""Export all Java sources of the My Time mod into a single formatted Word (.docx) file."""
from pathlib import Path
import re
from datetime import date

from docx import Document
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.oxml.ns import qn
from docx.oxml import OxmlElement

MOD_DIR = Path(__file__).resolve().parent.parent
PROJECT_DIR = MOD_DIR.parent
SRC_ROOT = MOD_DIR / 'src' / 'main' / 'java'
VERSION = re.search(r'^mod_version=(.+)$', (MOD_DIR / 'gradle.properties').read_text(encoding='utf-8'), re.M).group(1).strip()
OUT = PROJECT_DIR / f'mytime-1.21.1-neoforge-{VERSION}-source.docx'
FILES = sorted(SRC_ROOT.rglob('*.java'))


def set_run_font(run, ascii_font='Consolas', east_font='Microsoft YaHei', size=9.0, bold=False, color=None):
    run.font.name = ascii_font
    run.font.size = Pt(size)
    run.bold = bold
    if color is not None:
        run.font.color.rgb = RGBColor.from_string(color)
    rPr = run._element.get_or_add_rPr()
    rFonts = rPr.find(qn('w:rFonts'))
    if rFonts is None:
        rFonts = OxmlElement('w:rFonts')
        rPr.append(rFonts)
    rFonts.set(qn('w:ascii'), ascii_font)
    rFonts.set(qn('w:hAnsi'), ascii_font)
    rFonts.set(qn('w:eastAsia'), east_font)


def shade_cell(cell, fill):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement('w:shd')
    shd.set(qn('w:val'), 'clear')
    shd.set(qn('w:color'), 'auto')
    shd.set(qn('w:fill'), fill)
    tcPr.append(shd)


def set_cell_margins(cell, top=100, start=120, bottom=100, end=120):
    tcPr = cell._tc.get_or_add_tcPr()
    tcMar = OxmlElement('w:tcMar')
    for tag, val in (('top', top), ('start', start), ('bottom', bottom), ('end', end)):
        node = OxmlElement(f'w:{tag}')
        node.set(qn('w:w'), str(val))
        node.set(qn('w:type'), 'dxa')
        tcMar.append(node)
    tcPr.append(tcMar)


def set_table_borders(table, color='D7DEE8', size='4'):
    tblPr = table._tbl.tblPr
    borders = OxmlElement('w:tblBorders')
    for edge in ('top', 'left', 'bottom', 'right', 'insideH', 'insideV'):
        el = OxmlElement(f'w:{edge}')
        el.set(qn('w:val'), 'single')
        el.set(qn('w:sz'), size)
        el.set(qn('w:space'), '0')
        el.set(qn('w:color'), color)
        borders.append(el)
    tblPr.append(borders)


def set_col_width(cell, width):
    cell.width = width
    tcPr = cell._tc.get_or_add_tcPr()
    tcW = tcPr.find(qn('w:tcW'))
    if tcW is None:
        tcW = OxmlElement('w:tcW')
        tcPr.append(tcW)
    tcW.set(qn('w:w'), str(int(width.twips)))


def add_page_field(par, instr):
    run = par.add_run()
    begin = OxmlElement('w:fldChar'); begin.set(qn('w:fldCharType'), 'begin')
    text = OxmlElement('w:instrText'); text.set(qn('xml:space'), 'preserve'); text.text = instr
    sep = OxmlElement('w:fldChar'); sep.set(qn('w:fldCharType'), 'separate')
    val = OxmlElement('w:t'); val.text = '1'
    end = OxmlElement('w:fldChar'); end.set(qn('w:fldCharType'), 'end')
    for node in (begin, text, sep, val, end):
        run._r.append(node)
    set_run_font(run, ascii_font='Consolas', east_font='Microsoft YaHei', size=8.5, color='7A869A')


doc = Document()
doc.core_properties.title = f'我的时间 (My Time) v{VERSION} 源代码'
doc.core_properties.author = 'My Time Mod'
doc.core_properties.subject = 'Minecraft 1.21.1 NeoForge 模组完整 Java 源代码'

sec = doc.sections[0]
sec.page_width, sec.page_height = Cm(21.0), Cm(29.7)
sec.left_margin = sec.right_margin = Cm(1.5)
sec.top_margin, sec.bottom_margin = Cm(1.6), Cm(1.5)
sec.header_distance = sec.footer_distance = Cm(0.8)
sec.different_first_page_header_footer = True

normal = doc.styles['Normal']
normal.font.name = 'Microsoft YaHei'
normal.font.size = Pt(10)
normal._element.rPr.rFonts.set(qn('w:eastAsia'), 'Microsoft YaHei')

hp = sec.header.paragraphs[0]
hp.alignment = WD_ALIGN_PARAGRAPH.RIGHT
hr = hp.add_run(f'我的时间 (My Time) v{VERSION} — 源代码')
set_run_font(hr, ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=8.5, color='8A94A6')

fp = sec.footer.paragraphs[0]
fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
for text in ('第 ', None, ' 页 / 共 ', None, ' 页'):
    if text is None:
        add_page_field(fp, ' PAGE ' if not hasattr(add_page_field, 'toggle') else ' NUMPAGES ')
        add_page_field.toggle = not hasattr(add_page_field, 'toggle')
    else:
        r = fp.add_run(text)
        set_run_font(r, ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=8.5, color='7A869A')

# Cover page
for _ in range(4):
    doc.add_paragraph()
for text, size, bold, color, space_before in (
        ('我的时间 (My Time)', 30, True, '1F2D3D', 0),
        (f'v{VERSION} 源代码文档', 18, False, '3B6EA5', 6),
        ('Minecraft 1.21.1 · NeoForge 21.1.x · Java 21', 11, False, '6B778A', 10)):
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(space_before)
    set_run_font(p.add_run(text), ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=size, bold=bold, color=color)
for _ in range(3):
    doc.add_paragraph()

total_lines = sum(len(f.read_text(encoding='utf-8').splitlines()) for f in FILES)
info = [
    ('模组名称', '我的时间 (My Time)'),
    ('模组 ID', 'mytime'),
    ('版本', f'v{VERSION}'),
    ('对应成品', f'mytime-1.21.1-neoforge-{VERSION}.jar'),
    ('Java 源文件', f'{len(FILES)} 个'),
    ('代码总行数', f'{total_lines:,} 行'),
    ('生成日期', date.today().isoformat()),
]
t = doc.add_table(rows=len(info), cols=2)
t.alignment = WD_TABLE_ALIGNMENT.CENTER
set_table_borders(t, color='DDE3EC', size='4')
for i, (k, v) in enumerate(info):
    c0, c1 = t.rows[i].cells
    set_col_width(c0, Cm(4.0)); set_col_width(c1, Cm(9.0))
    shade_cell(c0, 'EEF3FA'); shade_cell(c1, 'FFFFFF')
    set_cell_margins(c0, 90, 120, 90, 120); set_cell_margins(c1, 90, 120, 90, 120)
    pk = c0.paragraphs[0]; pk.paragraph_format.space_after = Pt(0)
    set_run_font(pk.add_run(k), ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=9.5, bold=True, color='2C3E55')
    pv = c1.paragraphs[0]; pv.paragraph_format.space_after = Pt(0)
    set_run_font(pv.add_run(v), ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=9.5, color='263445')

p = doc.add_paragraph(); p.paragraph_format.space_before = Pt(26)
set_run_font(p.add_run(f'说明：本文件收录 v{VERSION} 成品 JAR 对应的全部 Java 源代码，按包路径与文件名排序。每个文件包含序号与路径标题，源码使用等宽字体原样排版，保留缩进与空行，可按文件标题定位查阅，也可直接复制代码。'),
             ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=9, color='6B778A')

# File index table
doc.add_page_break()
p = doc.add_paragraph(); p.paragraph_format.space_after = Pt(8)
set_run_font(p.add_run('文件目录'), ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=18, bold=True, color='1F2D3D')
t = doc.add_table(rows=1, cols=3)
set_table_borders(t, color='DDE3EC', size='4')
hdr = t.rows[0].cells
for idx, (txt, w) in enumerate((('序号', Cm(1.3)), ('文件路径（src/main/java/com/mytime/）', Cm(14.7)), ('行数', Cm(2.0)))):
    set_col_width(hdr[idx], w); shade_cell(hdr[idx], '3B6EA5'); set_cell_margins(hdr[idx], 60, 100, 60, 100)
    ph = hdr[idx].paragraphs[0]; ph.paragraph_format.space_after = Pt(0)
    set_run_font(ph.add_run(txt), ascii_font='Microsoft YaHei', east_font='Microsoft YaHei', size=9, bold=True, color='FFFFFF')
trPr = t.rows[0]._tr.get_or_add_trPr()
th = OxmlElement('w:tblHeader'); th.set(qn('w:val'), 'true'); trPr.append(th)

for i, f in enumerate(FILES, 1):
    rel = f.relative_to(SRC_ROOT / 'com' / 'mytime').as_posix()
    lc = len(f.read_text(encoding='utf-8').splitlines())
    cells = t.add_row().cells
    for idx, (txt, w) in enumerate(((f'{i:02d}', Cm(1.3)), (rel, Cm(14.7)), (str(lc), Cm(2.0)))):
        set_col_width(cells[idx], w); set_cell_margins(cells[idx], 35, 100, 35, 100)
        if i % 2 == 0:
            shade_cell(cells[idx], 'F6F8FB')
        pp = cells[idx].paragraphs[0]; pp.paragraph_format.space_after = Pt(0)
        if idx == 2:
            pp.alignment = WD_ALIGN_PARAGRAPH.RIGHT
        set_run_font(pp.add_run(txt), ascii_font='Consolas', east_font='Microsoft YaHei', size=8.5, color='263445')

# Source files
for i, f in enumerate(FILES, 1):
    rel_full = f.relative_to(MOD_DIR).as_posix()
    code = f.read_text(encoding='utf-8').replace('\t', '    ').splitlines()
    doc.add_page_break()
    p = doc.add_paragraph(); p.paragraph_format.space_before = Pt(0); p.paragraph_format.space_after = Pt(2)
    set_run_font(p.add_run(f'{i:02d} / {len(FILES):02d}  '), ascii_font='Consolas', east_font='Microsoft YaHei', size=14, bold=True, color='3B6EA5')
    set_run_font(p.add_run(f.name), ascii_font='Consolas', east_font='Microsoft YaHei', size=14, bold=True, color='1F2D3D')
    p = doc.add_paragraph(); p.paragraph_format.space_after = Pt(6)
    set_run_font(p.add_run(f'{rel_full}  ·  {len(code)} 行'), ascii_font='Consolas', east_font='Microsoft YaHei', size=8.5, color='7A869A')
    pPr = p._p.get_or_add_pPr()
    pbdr = OxmlElement('w:pBdr'); bottom = OxmlElement('w:bottom')
    bottom.set(qn('w:val'), 'single'); bottom.set(qn('w:sz'), '6'); bottom.set(qn('w:space'), '4'); bottom.set(qn('w:color'), 'C9D4E3')
    pbdr.append(bottom); pPr.append(pbdr)

    tbl = doc.add_table(rows=1, cols=1)
    tbl.autofit = False
    set_table_borders(tbl, color='E2E8F0', size='4')
    cell = tbl.rows[0].cells[0]
    set_col_width(cell, Cm(18.0))
    shade_cell(cell, 'F8FAFD')
    set_cell_margins(cell, 110, 140, 110, 140)
    for line_idx, line in enumerate(code):
        par = cell.paragraphs[0] if line_idx == 0 else cell.add_paragraph()
        pf = par.paragraph_format
        pf.space_before = Pt(0); pf.space_after = Pt(0)
        pf.line_spacing_rule = WD_LINE_SPACING.EXACTLY
        pf.line_spacing = Pt(10.2)
        set_run_font(par.add_run(line if line else ' '), ascii_font='Consolas', east_font='Microsoft YaHei', size=8.5, color='1E2A38')

doc.save(OUT)
print(OUT, OUT.stat().st_size, len(FILES), total_lines)