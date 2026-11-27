/* Deployment-time helper. Uses the explicitly authorized local Firebase CLI session.
 * Never bundled into Android; never prints or writes credentials. */
const fs=require('node:fs');
const path=require('node:path');
const root=path.resolve(__dirname,'..');
const project=JSON.parse(fs.readFileSync(path.join(root,'.firebaserc'),'utf8')).projects.default;
const cliDir=process.env.FIREBASE_CLI_DIR;
if(!cliDir)throw new Error('Set FIREBASE_CLI_DIR to the installed firebase-tools package directory.');
if(JSON.parse(fs.readFileSync(path.join(cliDir,'package.json'),'utf8')).version!=='15.37.0')throw new Error('This adapter is validated with firebase-tools 15.37.0.');
const auth=require(path.join(cliDir,'lib/auth.js'));
const {requireAuth}=require(path.join(cliDir,'lib/requireAuth.js'));
const {Client}=require(path.join(cliDir,'lib/apiv2.js'));
const {encodeFirestoreValue}=require(path.join(cliDir,'lib/firestore/encodeFirestoreValue.js'));
const prefix=`projects/${project}/databases/(default)`;
let client;
async function get(name){try{return (await client.get(`${prefix}/documents/${name}`)).body;}catch(e){if(e.status===404||e.context?.response?.statusCode===404||e.message?.includes('404'))return null;throw e;}}
async function commit(writes){return client.post(`${prefix}/documents:commit`,{writes});}
async function seed(){
    const bundles=JSON.parse(fs.readFileSync(path.join(root,'content/bundles.json'),'utf8')).bundles;
    let created=0,unchanged=0;
    for(const bundle of bundles)for(const event of JSON.parse(fs.readFileSync(path.join(root,'content',bundle,'data/events.json'),'utf8'))){
        const relative=`courseEvents/${event.id}`,old=await get(relative);
        if(old){const previous=Number(old.fields.sourceRevision.integerValue);if(previous>=event.sourceRevision){unchanged++;continue;}}
        const write={update:{name:`${prefix}/documents/${relative}`,fields:encodeFirestoreValue(event)},currentDocument:old?{updateTime:old.updateTime}:{exists:false}};
        await commit([write]);created++;
    }
    console.log(JSON.stringify({project,eventsWritten:created,existingSameOrNewer:unchanged}));
}
async function verificationUpdate(kind,id,value){
    if(!/^verification-[a-z0-9-]+$/.test(id||''))throw new Error('Only explicitly named verification records are allowed.');
    const collection=kind==='moderate'?'posts':'feedbackTickets',doc=await get(`${collection}/${id}`);
    if(!doc)throw new Error('Verification record does not exist.');
    const fields=kind==='moderate'?{moderationStatus:{stringValue:value}}:{status:{stringValue:'resolved'},resolution:{stringValue:'Automated live verification completed.'}};
    if(kind==='moderate'&&!['visible','hidden'].includes(value))throw new Error('Invalid moderation status.');
    await commit([{update:{name:doc.name,fields},updateMask:{fieldPaths:Object.keys(fields)},updateTransforms:[{fieldPath:'updatedAt',setToServerValue:'REQUEST_TIME'}],currentDocument:{updateTime:doc.updateTime}}]);
    console.log(JSON.stringify({project,collection,id,result:kind==='moderate'?value:'resolved'}));
}
(async()=>{
    const account=auth.getProjectDefaultAccount(root);if(!account)throw new Error('Run firebase login first.');
    await requireAuth({project,user:account.user,tokens:account.tokens});
    client=new Client({urlPrefix:'https://firestore.googleapis.com',apiVersion:'v1'});
    const [command,id,value]=process.argv.slice(2);
    if(command==='check'){
        const body=(await client.get(`${prefix}/collectionGroups/-/indexes`)).body;
        console.log(JSON.stringify({project,indexes:(body.indexes||[]).map(i=>({collection:i.name.split('/')[5],state:i.state,fields:i.fields.map(f=>f.fieldPath)}))},null,2));
    }else if(command==='seed-events'&&process.argv.includes('--apply'))await seed();
    else if(['moderate','resolve-ticket'].includes(command)&&process.argv.includes('--apply'))await verificationUpdate(command==='moderate'?'moderate':'ticket',id,value);
    else throw new Error('Use check, seed-events --apply, moderate verification-ID hidden|visible --apply, or resolve-ticket verification-ID --apply.');
})().catch(e=>{console.error(e.message);process.exitCode=1;});
