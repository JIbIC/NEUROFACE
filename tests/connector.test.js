const test=require("node:test");
const assert=require("node:assert/strict");
const fit=require("../bridge/Connector/ui/FaceStudio/fit.js");
const values=Array(40).fill(.25);
function fixture(groups,fail=false){
    const state={NoseWidth:0,JawWidth:.2};
    const writes=[];
    const api=fit(async(cmd,args)=>{
        assert.equal(cmd,"appearance.set_face_shape");
        assert.equal(args.entity_id,18);
        if(args.action==="list")return {data:{groups}};
        if(args.action==="get")return {value:state[args.group]};
        writes.push(args.group);
        if(fail&&args.group==="NoseWidth")return {success:false};
        state[args.group]=args.value;
        return {success:true};
    });
    return {api,state,writes};
}
test("use named channels only, clamp and restore",async()=>{
    const {api,state,writes}=fixture(["NoseWidth","JawWidth","Eye"]);
    assert.equal(await api.apply(values,18),2);
    assert.deepEqual(writes,["JawWidth","NoseWidth"]);
    assert.equal(state.JawWidth,-.65);
    await api.undo();
    assert.deepEqual(state,{NoseWidth:0,JawWidth:.2});
});
test("no guessing on missing identity, missing axes, invalid data or unreadable channels",async()=>{
    const {api,writes}=fixture(["Nose","Jaw"]);
    await assert.rejects(api.apply(values,18));
    await assert.rejects(api.apply(values,0));
    await assert.rejects(api.apply([],18));
    assert.deepEqual(writes,[]);
    const unknown=fixture(["JawWidth","EyeWidth"]);
    await assert.rejects(unknown.api.apply(values,18));
    assert.deepEqual(unknown.writes,[]);
});
test("partial failure rolls back verified writes",async()=>{
    const {api,state}=fixture(["NoseWidth","JawWidth"],true);
    await assert.rejects(api.apply(values,18));
    assert.deepEqual(state,{NoseWidth:0,JawWidth:.2});
    assert.equal(api.hasUndo(),false);
});
test("undo preserves newer manual edits",async()=>{
    const {api,state}=fixture(["NoseWidth"]);
    await api.apply(values,18);
    state.NoseWidth=.9;
    await assert.rejects(api.undo());
    assert.equal(state.NoseWidth,.9);
});
test("F8 panel applies and reverts a profile via the SDK",async()=>{
    const vm=require("node:vm"), fs=require("node:fs");
    const dir=__dirname+"/../bridge/Connector/ui/FaceStudio/";
    const trigger=JSON.parse(fs.readFileSync(dir+"uimod_manifest.json")).triggers[0];
    const triggers=JSON.parse(fs.readFileSync(dir+"uimod_manifest.json")).triggers;
    assert.ok(triggers.some(t=>t.type==="game_mode" && t.mode==="CharacterCustomize" && t.id));
    assert.equal(trigger.key,"F8");
    assert.ok(trigger.id);
    const elements={};
    for(const [,id] of fs.readFileSync(dir+"index.html","utf8").matchAll(/id="(\w+)"/g))
        elements[id]={style:{}};
    let open,value=.3;
    const context=vm.createContext({
        document:{getElementById:id=>elements[id]},
        window:{studioProfile:{values,time:"11:22"}},
        inzoi:{
            view:{hover:()=>{}},
            trigger:{onActivated:f=>{open=f;}},
            data:{query:async()=>({entity_id:18})},
            cli:{execute:async(_,args)=>{
                if(args.action==="list")return ["NoseWidth"];
                if(args.action==="set")value=args.value;
                return value;
            }}
        }
    });
    for(const file of ["fit.js","app.js"])vm.runInContext(fs.readFileSync(dir+file,"utf8"),context);
    assert.equal(elements.panel.style.display,"block");
    elements.close.onclick();
    assert.equal(elements.launcher.style.display,"block");
    elements.launcher.onclick();
    assert.equal(elements.panel.style.display,"block");
    elements.close.onclick();
    open(triggers.find(t=>t.type==="game_mode"));
    assert.equal(elements.panel.style.display,"block");
    elements.close.onclick();
    open(trigger);
    assert.equal(elements.panel.style.display,"block");
    assert.match(elements.info.textContent,/11:22/);
    await elements.apply.onclick();
    assert.equal(value,-.083);
    assert.equal(elements.undo.disabled,false);
    await elements.undo.onclick();
    assert.equal(value,.3);
    assert.equal(elements.undo.disabled,true);
});
test("visible before any key event, recovers when the SDK arrives late",()=>{
    const vm=require("node:vm"), fs=require("node:fs");
    const dir=__dirname+"/../bridge/Connector/ui/FaceStudio/";
    const html=fs.readFileSync(dir+"index.html","utf8");
    assert.match(html,/<section id="panel">/);
    const elements={};
    for(const [,id] of html.matchAll(/id="(\w+)"/g))elements[id]={style:{}};
    let retry;
    const context=vm.createContext({
        document:{getElementById:id=>elements[id]},
        window:{studioProfile:{values,time:"11:22"}},
        setTimeout:f=>{retry=f;}
    });
    for(const file of ["fit.js","app.js"])vm.runInContext(fs.readFileSync(dir+file,"utf8"),context);
    assert.equal(elements.panel.style.display,"block");
    assert.match(elements.info.textContent,/SDK/);
    context.inzoi={view:{},cli:{},data:{}};
    retry();
    assert.match(elements.info.textContent,/11:22/);
    assert.equal(elements.apply.disabled,false);
});
