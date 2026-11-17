#!/usr/bin/env python3
"""Pocket6502 research-inspired joint hand/position/geometry optimizer.
Proxy costs only: not experimentally calibrated or measured WPM.
Word frequencies come from INPUT -> WORDS's English list (wordfreq), or --corpus
in its format: WORD<TAB>ZIPF<TAB>..., where ZIPF is log10 of a word's frequency per
billion words.
"""
import argparse, collections, math, random, json
from typing import NamedTuple
from pathlib import Path

DEFAULT=Path(__file__).resolve().parent.parent/'android/shared/words/src/main/assets/word_lists/english.txt'
GEOMETRIES=[(5,3),(4,4),(6,3),(7,2),(4,5)]
# The app's SPLIT today (StripLayers.kt): A-M left, N-Z right, 3 across and 5 down; its other 2 cells a strip are keys such as CTRL.
SPLIT_GEOMETRY=(5,3); SPLIT_LAYOUT=list('ABCDEFGHIJKLM..NOPQRSTUVWXYZ..')
RETRO='PRINT INPUT GOTO GOSUB RETURN POKE PEEK LOAD SAVE RUN LIST NEW IF THEN ELSE FOR NEXT STEP DIM DATA READ RESTORE OPEN CLOSE GET CHR ASC SYS WAIT REM AND OR NOT TO STOP END LET'.split()
BASE_L='QWERTASDFGZXCVB'; BASE_R='YUIOPHJKLNM'
ALPHABET='ABCDEFGHIJKLMNOPQRSTUVWXYZ'
# QWERTY's letters by row, and the pairs side by side or one above the other on the same hand: what a QWERTY typist knows where to find.
QWERTY_ROWS=['QWERTYUIOP','ASDFGHJKL','ZXCVBNM']
QWERTY_NEIGHBOURS=[(a,b) for a,b in [*((a,b) for row in QWERTY_ROWS for a,b in zip(row,row[1:])),*((up[i],down[i]) for up,down in zip(QWERTY_ROWS,QWERTY_ROWS[1:]) for i in range(len(down)))] if (a in BASE_L)==(b in BASE_L)]

class Profile(NamedTuple):
    """How much each proxy counts: QWERTY reading-order displacement, a bonus for bigrams across hands, QWERTY neighbours kept close, letters kept on their QWERTY hand."""
    name:str; visual:float; alternation:float; neighbours:float=0.0; side:float=0.0

PROFILES=[Profile('speed',0.0,0.40),Profile('balanced',0.23,0.25),Profile('familiar',0.65,0.15),Profile('qwerty',0.0,0.0,1.0,2.0)]

def corpus(path, top, retro_weight):
    items=[]
    for line in path.read_text(encoding='utf8').splitlines():
        s=line.split('\t')
        if len(s)<2 or not (s[0].isascii() and s[0].isalpha()): continue
        try: zipf=float(s[1])
        except ValueError: continue
        items.append((s[0].upper(),10**zipf))
    items.sort(key=lambda x:-x[1]); items=items[:top]
    if not items: raise ValueError('No WORD<TAB>ZIPF records in corpus')
    total=sum(n for _,n in items); words=collections.Counter()
    for w,n in items: words[w]+=(1-retro_weight)*n/total
    for w in RETRO:words[w]+=retro_weight/len(RETRO)
    singles=collections.Counter(); pairs=collections.Counter()
    for word,f in words.items():
        for ch in word: singles[ch]+=f
        for a,b in zip(word,word[1:]):pairs[a,b]+=f
    st=sum(singles.values()); pt=sum(pairs.values())
    return {k:v/st for k,v in singles.items()},[(a,b,v/pt) for (a,b),v in pairs.items()],len(items)

def feasible(rows,cols,width,height,viewport,min_key,gap):
    # Symmetric strips. The screen width is the total available landscape width.
    kw=(width-viewport-2*(cols-1)*gap)/(2*cols)
    kh=(height-(rows-1)*gap)/rows
    k=min(kw,kh)
    return k>=min_key-1e-9,round(k,3),round(width-2*(cols*k+(cols-1)*gap),3)

def layout_cost(state,rows,cols,keymm,singles,pairs,profile):
    # State is a permutation of 26 letters and '.' across two grids.
    cells=rows*cols; pos={ch:(i//cells,(i%cells)//cols,(i%cells)%cols) for i,ch in enumerate(state) if ch!='.'}
    def d(a,b):
        _,r1,c1=pos[a];_,r2,c2=pos[b]
        return math.hypot((r1-r2)*1.0,(c1-c2)*0.9)
    # Empirical coefficients are NOT asserted; normalized Fitts-like cost and alternation proxy.
    motion=0.0; cross=0.0
    for a,b,p in pairs:
        if a==b: continue
        if pos[a][0]==pos[b][0]: motion+=p*math.log2(1+d(a,b)*keymm/(0.75*keymm))
        else: cross+=p
    # Key discovery: displacement from QWERTY flow in reading order on this grid, including cross-hand penalty.
    reference={ch:(0,i) for i,ch in enumerate(BASE_L)}
    reference.update({ch:(1,i) for i,ch in enumerate(BASE_R)})
    visual=0.0; hand_changes=0.0
    for ch,weight in singles.items():
        h,r,c=pos[ch]; bh,bi=reference[ch]
        visual+=weight*(abs(r-bi//cols)/max(rows-1,1)+abs(c-bi%cols)/max(cols-1,1)+1.5*(h!=bh))
        hand_changes+=weight*(h!=bh)
    # QWERTY's neighbours: apart on one strip costs their distance beyond touching; on two strips, as much as the strip's far corners.
    far=math.hypot(rows-1,(cols-1)*0.9)
    neighbours=sum(d(a,b)-1 if pos[a][0]==pos[b][0] else far for a,b in QWERTY_NEIGHBOURS)/(len(QWERTY_NEIGHBOURS)*far)
    # Prefer frequent letters in middle vertical rows, but don't claim anatomical calibration.
    reach=sum(singles[ch]*(abs(pos[ch][1]-(rows-1)/2)/rows+0.35*abs(pos[ch][2]-(cols-1)/2)/cols) for ch in ALPHABET)
    # Holes scattered in the middle of active keys are visually confusing.
    holes=0
    for hand in (0,1):
        seq=state[hand*cells:(hand+1)*cells]
        occupied=[i for i,x in enumerate(seq) if x!='.']
        if occupied:
            last=max(occupied)
            holes+=sum(1 for x in seq[:last] if x=='.')/cells
    # Score is proxy, not time in seconds. Larger alternation bonus encourages splitting frequent bigrams.
    return (motion+0.33*reach+0.10*holes+profile.visual*visual+profile.neighbours*neighbours+profile.side*hand_changes-profile.alternation*cross,
            {'motion':motion,'reach':reach,'visual':visual,'neighbours':neighbours,'cross_bigram_share':cross,'hand_change_letter_mass':hand_changes,'holes':holes})

def optimize(rows,cols,keymm,singles,pairs,profile,iterations,seeds):
    cells=rows*cols
    if 2*cells<26: raise ValueError('Insufficient cells')
    init=list(BASE_L+'.'*(cells-15)+BASE_R+'.'*(cells-11))
    split=layout_cost(SPLIT_LAYOUT,rows,cols,keymm,singles,pairs,profile)[0] if (rows,cols)==SPLIT_GEOMETRY else None
    best=init[:]; bv,bd=layout_cost(best,rows,cols,keymm,singles,pairs,profile)
    baseline=bv
    for seed in range(seeds):
        rng=random.Random(6502+seed*131+rows*17+cols)
        state=init[:] if seed==0 else best[:]
        cur,_=layout_cost(state,rows,cols,keymm,singles,pairs,profile)
        for t in range(iterations):
            i,j=rng.sample(range(2*cells),2)
            if state[i]==state[j]: continue
            state[i],state[j]=state[j],state[i]
            value,detail=layout_cost(state,rows,cols,keymm,singles,pairs,profile)
            temp=0.025*(1-t/iterations)**1.5+0.0001
            if value<=cur or rng.random()<math.exp(max(-700,(cur-value)/temp)):
                cur=value
                if value<bv:best=state[:];bv=value;bd=detail
            else:state[i],state[j]=state[j],state[i]
    return {'rows':rows,'cols':cols,'key_mm':keymm,'baseline_score':baseline,'score':bv,'improvement_pct':100*(baseline-bv)/abs(baseline),'split_score':split,'improvement_vs_split_pct':None if split is None else 100*(split-bv)/abs(split),'metrics':bd,'left':[' '.join(best[r*cols:(r+1)*cols]) for r in range(rows)],'right':[' '.join(best[cells+r*cols:cells+(r+1)*cols]) for r in range(rows)],'letters_left':sum(x!='.' for x in best[:cells]),'letters_right':sum(x!='.' for x in best[cells:])}

def main():
    p=argparse.ArgumentParser();p.add_argument('--corpus',type=Path,default=DEFAULT);p.add_argument('--words',type=int,default=5000);p.add_argument('--retro-weight',type=float,default=.30);p.add_argument('--width-mm',type=float,default=170);p.add_argument('--height-mm',type=float,default=75);p.add_argument('--viewport-mm',type=float,default=90);p.add_argument('--min-key-mm',type=float,default=9.5);p.add_argument('--gap-mm',type=float,default=1);p.add_argument('--iterations',type=int,default=20000);p.add_argument('--seeds',type=int,default=3);p.add_argument('--output',type=Path,default=Path('pocket6502_joint_results.json'))
    p.add_argument('--geometry',action='append',choices=[f'{c}x{r}' for r,c in GEOMETRIES],help='COLSxROWS per strip, repeatable; SPLIT is 3x5. Default: all')
    a=p.parse_args(); singles,pairs,n=corpus(a.corpus,a.words,a.retro_weight)
    geometries=[(r,c) for r,c in GEOMETRIES if a.geometry is None or f'{c}x{r}' in a.geometry]
    candidates=[]; infeasible=[]
    for rows,cols in geometries:
        ok,k,viewport=feasible(rows,cols,a.width_mm,a.height_mm,a.viewport_mm,a.min_key_mm,a.gap_mm)
        if not ok or rows*cols<13:infeasible.append({'geometry':f'{cols}x{rows}','max_key_mm':k,'reason':'min key or viewport constraint'});continue
        for profile in PROFILES:
            result=optimize(rows,cols,k,singles,pairs,profile,a.iterations,a.seeds)
            result.update({'profile':profile.name,'weights':profile._asdict(),'actual_viewport_mm':viewport})
            candidates.append(result)
    data={'assumptions':{'width_mm':a.width_mm,'height_mm':a.height_mm,'min_viewport_mm':a.viewport_mm,'min_key_mm':a.min_key_mm,'gap_mm':a.gap_mm,'corpus':str(a.corpus),'words':n,'retro_weight':a.retro_weight,'iterations':a.iterations,'seeds':a.seeds,'note':'Model scores are NOT WPM or empirically validated.'},'infeasible':infeasible,'results':candidates}
    a.output.write_text(json.dumps(data,indent=2))
    print('ASSUMPTIONS',data['assumptions'])
    print('INFEASIBLE',infeasible)
    for r in candidates:
        print('\n',f"{r['cols']}x{r['rows']}",r['profile'],'key_mm',r['key_mm'],'score',round(r['score'],5),'gain%',round(r['improvement_pct'],2),*(() if r['split_score'] is None else ('SPLIT',round(r['split_score'],5),'gain_vs_SPLIT%',round(r['improvement_vs_split_pct'],2))),'cross',round(r['metrics']['cross_bigram_share'],3),'hand_change',round(r['metrics']['hand_change_letter_mass'],3))
        for l,rr in zip(r['left'],r['right']):print(' ',l,' | ',rr)
    print('\nJSON',a.output)
if __name__=='__main__':main()
