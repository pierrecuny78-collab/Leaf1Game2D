import json,csv,hashlib
from pathlib import Path
root=Path(__file__).resolve().parent; out=root/'packs';out.mkdir(exist_ok=True)
plans=['fang','scorpion','serpent','tortoise','bird','insect','crab','fox','ape','fish','spider','stag','shark','eastern_dragon','golem','wyvern']
elements=['feu','eau','plante','foudre','glace','ombre','lumiere','terre','vent','cosmos']
stages=[('oeuf',0.35),('bebe',0.45),('enfant',0.58),('jeune',0.72),('adolescent',0.86),('adulte',1.0),('alpha',1.18),('ancien',1.38),('legendaire',1.62),('transcendant',1.95)]
skills=['souffle','griffes','aura','charge','bouclier','tempete','regeneration','ultime','domaine','transcendance']
rows=[]
for lineage in range(2000):
    plan=plans[lineage%16]; element=elements[(lineage//16)%10]; family=lineage//50
    for si,(stage,scale) in enumerate(stages):
        seed=int(hashlib.sha256(f'{lineage}-{si}'.encode()).hexdigest()[:8],16)
        rows.append({'lineage_id':lineage,'form_id':lineage*10+si,'plan':plan,'element':element,'family_pack':family,
        'stage':si+1,'stage_name':stage,'scale':scale,'seed':seed,
        'stats_multiplier':round(0.55+si*0.28,2),'skill':skills[si],
        'artwork':f'packs/family-{family:02d}/art/{lineage:04d}-{si+1}.webp',
        'glb':f'packs/family-{family:02d}/glb/{lineage:04d}-{si+1}.glb',
        'status':'generated_subset' if lineage<16 and si in (0,2,5,7,9) else 'planned_not_generated',
        'ai_generated':False,'trellis_ready':True})
with open(out/'manifest-2000x10.jsonl','w') as f:
    for r in rows:f.write(json.dumps(r,ensure_ascii=False,separators=(',',':'))+'\n')
with open(out/'manifest-2000x10.csv','w',newline='') as f:
    w=csv.DictWriter(f,fieldnames=rows[0].keys());w.writeheader();w.writerows(rows)
packs=[]
for family in range(40):
    packs.append({'pack':f'family-{family:02d}','lineages':50,'forms':500,
      'estimated_artwork_mb':90,'estimated_glb_mb':175,'estimated_combined_mb':265,
      'import':'zip dans Téléchargements, validation manifeste+hash, cache app, suppression pack par pack'})
plan={'architecture':'2000 lignées x 10 stades = 20000 formes','packs':packs,
 'estimated_total_artwork_gb':3.6,'estimated_total_glb_gb':7.0,'estimated_total_combined_gb':10.6,
 'note':'Estimations honnêtes; sous-ensemble réel visualisable = 16 lignées artworks + 80 GLB 5 stades; 20000 formes non générées.',
 'cache':'APK base sans packs; packs importables/téléchargeables par famille, cache LRU, suppression individuelle, fallback artwork/placeholder élégant.'}
(out/'pack-plan-20000.json').write_text(json.dumps(plan,ensure_ascii=False,indent=1))
print(len(rows),'forms',len(packs),'packs')
