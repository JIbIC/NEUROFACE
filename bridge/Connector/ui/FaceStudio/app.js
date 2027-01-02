(function(){
    const el = id => document.getElementById(id);
    const panel=el("panel"), profile=window.studioProfile;
    const fit=studioFit((cmd,args)=>inzoi.cli.execute(cmd,args));
    let busy=false;
    function state() {
        el("apply").disabled=busy || !profile || fit.hasUndo();
        el("undo").disabled=busy || !fit.hasUndo();
        el("refresh").disabled=busy || fit.hasUndo();
        el("close").disabled=busy;
    }
    function show(){
        panel.style.display="block";
        el("info").textContent=profile ? "Профиль от "+profile.time : "Отправь профиль из Android и нажми «Обновить профиль».";
        state();
    }
    inzoi.trigger.onActivated(t=>{if(t.type==="keybind" && t.key==="F8")show();});
    panel.onmouseenter=()=>inzoi.view.hover(true);
    panel.onmouseleave=()=>inzoi.view.hover(false);
    el("close").onclick=()=>{inzoi.view.hover(false);panel.style.display="none";inzoi.view.hide();};
    el("refresh").onclick=()=>{inzoi.view.hover(false);inzoi.view.reload();};
    async function perform(restore) {
        if(busy)return;
        busy=true;state();el("status").textContent="Связь с игрой…";
        try {
            if(restore){await fit.undo();el("status").textContent="Исходные значения восстановлены.";}
            else {
                const result=await inzoi.data.query("zoi","getCurrent");
                const zoi=result && (result.data || result.result || result);
                const count=await fit.apply(profile.values,zoi && (zoi.entity_id || zoi.entityId || zoi.id));
                el("status").textContent="Игра подтвердила параметров: "+count+". Проверь лицо и сохрани ZOI.";
            }
        } catch(e){el("status").textContent=String(e);}
        finally{busy=false;state();}
    }
    el("apply").onclick=()=>perform(false);
    el("undo").onclick=()=>perform(true);
})();
