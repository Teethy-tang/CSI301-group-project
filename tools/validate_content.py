"""Validate shipped bundles and source PDF integrity. Run: python tools/validate_content.py"""
from pathlib import Path
import json, hashlib, re
import pymupdf
ROOT=Path(__file__).resolve().parents[1]/'content'
def load(p):return json.loads(p.read_text(encoding='utf-8-sig'))
def validate(root=ROOT):
 index=load(root/'bundles.json');assert index['schemaVersion']==1
 versions=set();total=0
 for relative in index['bundles']:
  assert re.fullmatch(r'courses/[A-Za-z0-9_-]+',relative)
  base=root/relative; manifest=load(base/'data/manifest.json');version=manifest['courseVersionId'];assert version not in versions;versions.add(version)
  assert manifest['schemaVersion']==1 and manifest['datasetKind']=='reference'
  assert set(manifest['files'])=={'course.json','lectures.json','nodes.json','edges.json','materials.json','events.json'}
  data={f:load(base/'data'/f) for f in manifest['files']};course=data['course.json']
  assert course['id']==manifest['courseId'] and course['courseVersionId']==version
  ids={}
  for kind in ['lectures','nodes','edges','materials','events']:
   values=data[kind+'.json'];ids[kind]={x['id']:x for x in values};assert len(values)==len(ids[kind])
   for v in values:assert v['courseVersionId']==version
  assert set(manifest['coverage']['lectureIds'])==set(ids['lectures'])
  assert manifest['coverage']['nodeCount']==len(ids['nodes'])
  overview=course.get('overviewNodeIds',[])
  assert isinstance(overview,list) and len(overview)<=6 and len(set(overview))==len(overview)
  assert all(n in ids['nodes'] and ids['nodes'][n]['verificationStatus']=='reviewed' for n in overview)
  if course['academicYear']=='2025/26':assert not course['scheduleEnabled']
  for material in ids['materials'].values():
   path=material['pdfPath'];assert re.fullmatch(r'pdf/[\w.-]+\.pdf',path)
   pdf=base/path;assert pdf.is_file()
   assert hashlib.sha256(pdf.read_bytes()).hexdigest()==material['sha256']
   with pymupdf.open(pdf) as doc:assert len(doc)==material['pageCount']
  def source(ref):
   assert ref.get('materialId') or ref.get('url')
   if ref.get('materialId'):
    m=ids['materials'][ref['materialId']]
    if ref.get('pageNumber') is not None:assert type(ref['pageNumber']) is int and 1<=ref['pageNumber']<=m['pageCount']
  for ref in course['sources']:source(ref)
  for info in course['staff']+course['teachingInfo']:
   assert info.get('value') is None or isinstance(info['value'],str)
   assert info['verificationStatus'] in ['unreviewed','reviewed','conflict']
   for ref in info['sources']:source(ref)
  for staff in course['staff']:
   assert staff['value'] and '/' not in staff['value'], 'One teacher per staff entry'
   for key in ['officeHour','office']:
    info=staff.get(key)
    if info is not None:
     assert info['value'] and info['verificationStatus'] in ['unreviewed','reviewed','conflict']
     assert info['sources']
     for ref in info['sources']:source(ref)
  for info in course['teachingInfo']:assert info.get('kind','general') in ['lecture','lab_tutorial','general']
  lecture_labels=set()
  for l in ids['lectures'].values():
   number=l['lectureNumber'];suffix=l.get('lectureSuffix')
   assert type(number) is int and number>0
   assert suffix is None or (isinstance(suffix,str) and re.fullmatch(r'[A-Z]',suffix))
   label=(number,suffix);assert label not in lecture_labels;lecture_labels.add(label)
   assert l['courseId']==course['id']
   for m in l['materialIds']:assert m in ids['materials']
   for ref in l['sources']:source(ref)
  for n in ids['nodes'].values():
   assert n['lectureId'] in ids['lectures'] and n['courseId']==course['id'] and n['verificationStatus']=='reviewed'
   for ref in n['sources']:source(ref)
  adjacency={id:[] for id in ids['nodes']};pairs=set()
  for e in ids['edges'].values():
   a,b=e['fromNodeId'],e['toNodeId'];assert a in adjacency and b in adjacency and a!=b
   assert e['type'] in ['prerequisite','related'] and e['reason']
   pair=(e['type'],*(sorted([a,b]) if e['type']=='related' else [a,b]));assert pair not in pairs;pairs.add(pair)
   if e['type']=='prerequisite':adjacency[a].append(b)
   for ref in e['sources']:source(ref)
  active=set();visited=set()
  def dfs(n):
   assert n not in active,'Prerequisite cycle'
   if n in visited:return
   active.add(n)
   for to in adjacency[n]:dfs(to)
   active.remove(n);visited.add(n)
  for n in adjacency:dfs(n)
  for e in ids['events'].values():
   assert e['sourceRevision']>=1 and e['sourceStatus'] in ['active','cancelled']
   if e['timeStatus']=='confirmed':assert e['startAt'] is not None and re.search(r'(Z|[+-]\d\d:\d\d)$',e['startAt'])
   elif e['timeStatus']=='date_only':assert e['dateOnly'] is not None and e['startAt'] is None
   elif e['timeStatus']=='unknown':assert e['startAt'] is None and e['dateOnly'] is None
   else:assert e['timeStatus']=='conflict'
   if e['scopeStatus']=='unknown':assert not e['scopeNodeIds'] and not e['scopeLectureIds']
   for n in e['scopeNodeIds']:assert n in ids['nodes']
   for l in e['scopeLectureIds']:assert l in ids['lectures']
   for ref in e['sourceRefs']:source(ref)
  total+=len(ids['nodes']);print(f"PASS {course['code']}: {len(ids['lectures'])} lectures, {len(ids['nodes'])} nodes, {len(ids['edges'])} edges, {len(ids['events'])} events")
 print(f'PASS {len(versions)} bundles / {total} nodes / all PDF hashes and physical pages')
if __name__=='__main__':validate()
