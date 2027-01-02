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
