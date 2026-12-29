"""Use the regular base APK and Lit APK locally. No APK bytes go into CI."""
import struct
import sys
from pathlib import Path
from verify_amoled_apk_contract import load, insns, ref

def verify(path, lit):
    ns = "blinkitlit" if lit else "blinkit"
    source = Path(f"patches/src/main/kotlin/dev/vtsal/{ns}/patches/ExperiencePatches.kt").read_text()
    rv = "Landroidx/recyclerview/widget/RecyclerView;"
    fling = "Landroidx/recyclerview/widget/t1;"
    dialog = "Lcom/google/android/material/bottomsheet/" + ("e;" if lit else "d;")
    lambda_type = "Landroidx/navigationevent/compose/e;"
    method = "I" if lit else "F"
    assert f'definingClass = "{lambda_type}", name = "{method}"' in source
    assert f'definingClass = "{dialog}"' in source
    obj = "Ljava/lang/Object;"
    paragraph = "Landroidx/compose/ui/text/a;"
    required = {
        (paragraph, "d"): ("V", ["Landroidx/compose/ui/graphics/s;"], 17, 7),
        (rv, "onInterceptTouchEvent"): ("Z", ["Landroid/view/MotionEvent;"], 1, 11),
        (rv, "setScrollState"): ("V", ["I"], 1, 4),
        (fling, "a"): ("V", ["I", "I"], 17, 15),
        (dialog, "onStart"): ("V", [], 17, 3),
        (lambda_type, method): (obj, [obj, obj], 17, 29),
    }
    pdp = False
    for _, data, (classes, strings, types, fields, methods) in load(path):
        pdp |= "Lcom/blinkit/quickdelivery/ui/screens/pdp/PdpActivity;" in classes
        for owner, name in list(required):
            if owner not in classes:
                continue
            ret, params, flags, regs = required.pop((owner, name))
            matches = [m for m in classes[owner]["methods"] if m[:4] == (name, ret, params, flags)]
            assert len(matches) == 1, (owner, name)
            offset = matches[0][-1]
            assert struct.unpack_from("<H", data, offset)[0] == regs
            code = [(op, words, ref(op, words, strings, types, fields, methods))
                    for _, op, words in insns(data, offset)]
            if owner == paragraph:
                hits = [i for i,(op,w,r) in enumerate(code) if op==0x6e and
                        r == ("Landroid/text/Layout;", "draw", "V", ["Landroid/graphics/Canvas;"])]
                assert len(hits)==1
                i=hits[0]
                assert code[i][1][0]==0x206e and code[i][1][2]==0x34
                assert code[i-3][1][0]==0x365b and code[i-3][2][2]=="Landroid/graphics/Canvas;"
            if owner == fling:
                assert any(r == (fling, "g", rv) for _, _, r in code)
                assert any(op == 0x74 and r[:2] == ("Landroid/widget/OverScroller;", "fling")
                           for op, _, r in code)
            if owner == lambda_type:
                sites = [i for i, (op, words, r) in enumerate(code) if op == 0x77
                         and words[2] == 13 and words[0] >> 8 == 8
                         and r[:2] == ("Lcom/blinkit/blink/elements/compose/elements/text/e;", "a")]
                assert len(sites) == 3
                i = sites[1]
                assert code[i-6][1][2] == 13 and code[i-6][1][0] >> 8 == 12
                assert code[i-5][0] == 0x0c and code[i-5][1][0] >> 8 == 13
                assert code[i-3][1] == (0x1413, 62)
    assert pdp and not required, required
    print(ns, "motion hooks verified against DEX definitions and call operands")

if __name__ == "__main__":
    verify(sys.argv[1], False)
    verify(sys.argv[2], True)
