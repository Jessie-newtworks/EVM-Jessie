"""Extract the static text, number formats, widths and section rows of the Detail and Checks sheets
from the v7.2 template into TSV resources the desktop app renders with the engine's values.
usage: python3 -I extract_layout.py TEMPLATE OUTDIR"""
import sys, warnings, openpyxl
from openpyxl.utils import get_column_letter
warnings.filterwarnings('ignore')
wb = openpyxl.load_workbook(sys.argv[1])
out = sys.argv[2]
for name, maxcol in [('Detail', 21), ('Checks', 4)]:
    ws = wb[name]
    with open(f'{out}/{name}.tsv', 'w', encoding='utf-8') as f:
        f.write('#addr\tkind\tbold\tfmt\ttext\n')
        for row in ws.iter_rows(max_col=maxcol):
            for c in row:
                v = c.value
                fmt = c.number_format or 'General'
                bold = '1' if (c.font and c.font.b) else '0'
                if v is None:
                    if fmt != 'General':
                        f.write(f'{c.coordinate}\tE\t{bold}\t{fmt}\t\n')
                    continue
                kind = 'F' if isinstance(v, str) and v.startswith('=') else 'T'
                text = '' if kind == 'F' else str(v).replace('\t', ' ').replace('\n', ' ')
                f.write(f'{c.coordinate}\t{kind}\t{bold}\t{fmt}\t{text}\n')
    with open(f'{out}/{name}.cols', 'w') as f:
        for i in range(1, maxcol + 1):
            L = get_column_letter(i)
            w = ws.column_dimensions[L].width if L in ws.column_dimensions else None
            f.write(f'{L}\t{w or 10}\n')
