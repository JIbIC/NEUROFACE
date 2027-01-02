(function(){
    const el = id => document.getElementById(id);
    const panel=el("panel"), profile=window.studioProfile;
    const launcher=el("launcher");
    function hover(over) {
        if(typeof inzoi!=="undefined" && inzoi.view && inzoi.view.hover) inzoi.view.hover(over);
    }
    function expand(){
        launcher.style.display="none";
        panel.style.display="block";
    }
    for(const node of [panel,launcher]){
        node.onmouseenter=()=>hover(true);
        node.onmouseleave=()=>hover(false);
    }
    el("close").onclick=()=>{
        hover(false);
        panel.style.display="none";
        launcher.style.display="block";
    };
    launcher.onclick=()=>{hover(false);expand();};
    expand();
    if(typeof studioFit!=="function"){
        el("info").textContent="Ошибка загрузки fit.js. Обнови файлы Connector в Bridge и перезапусти игру.";
        return;
    }
    function start(attempt){
        if(typeof inzoi==="undefined" || !inzoi.cli || !inzoi.data || !inzoi.view){
            el("info").textContent="Нет связи с игровым SDK. Проверь поддержку UI-модов в игре.";
            if(attempt<40)setTimeout(()=>start(attempt+1),250);
            return;
        }
        init();
    }
    start(0);
    function init(){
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
        show();
        if(inzoi.trigger && inzoi.trigger.onActivated){
            inzoi.trigger.onActivated(t=>{
                if(t && (t.type==="game_mode" || t.type==="keybind" || t.id==="studio.capture.open" || t.id==="studio.capture.editor")){
                    expand();
                    show();
                }
            });
        }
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
    }
})();
