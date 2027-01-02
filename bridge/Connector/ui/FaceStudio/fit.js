// Initial portrait proportions, not measured game limits. Do not guess raw offsets or axis directions.
function studioFit(execute) {
    const key = s => s.toLowerCase().replace(/[^a-z0-9]/g, "");
    const pending = [];
    function plan(values, groups) {
        if (!Array.isArray(values) || values.length !== 40 || !values.every(Number.isFinite))
            throw Error("Нужен новый профиль из Bridge.");
        if (!Array.isArray(groups)) throw Error("Неизвестный формат списка групп.");
        const names = groups.map(g => typeof g === "string" ? g : g && (g.group || g.name || g.GroupName))
            .filter(n => typeof n === "string");
        const changes = [];
        function add(aliases, ratio, center, span) {
            const group = names.find(n => aliases.includes(key(n)));
            if (!group || ratio <= 0 || ratio > 2 || changes.some(c => c.group === group)) return;
            const value = Math.max(-0.65, Math.min(0.65, (ratio-center)/span));
            changes.push({group, value:Math.round(value*1000)/1000});
        }
        add(["facewidth","headwidth"], values[0], .76, .23);
        add(["jawwidth","jawbonewidth"], values[2], .82, .22);
        add(["eyewidth","eyeswidth"], (values[8]+values[9])/2, .205, .085);
        add(["eyeheight","eyesheight"], (values[10]+values[11])/2, .072, .05);
        add(["eyedistance","eyespacing","eyesdistance"], values[12], .24, .10);
        add(["nosewidth","nosebasewidth"], values[16], .26, .12);
        add(["noselength"], values[3], .29, .13);
        add(["mouthwidth","lipwidth"], values[23], .36, .14);
        add(["chinwidth"], values[28], .42, .20);
        add(["chinlength"], values[29], .16, .08);
        if (!changes.length) throw Error("Не найдены однозначные группы. Ответ игры: "+JSON.stringify(groups).slice(0,600));
        return changes;
    }
    async function run(action, args) {
        const r = await execute("appearance.set_face_shape", Object.assign({action}, args));
        if (r === false || (r && (r.error || r.success === false || r.ok === false)))
            throw Error("Игра отклонила "+action+": "+JSON.stringify(r).slice(0,180));
        return r && (r.data || r.result || r);
    }
    async function read(target) {
        const r = await run("get",target);
        const n = typeof r === "number" ? r : r && r.value;
        if (!Number.isFinite(n) || Math.abs(n)>1) throw Error("Нет однозначного значения "+target.group);
        return n;
    }
    async function write(target, value) {
        await run("set",Object.assign({value},target));
        if (Math.abs(await read(target)-value)>.002) throw Error("Игра не подтвердила "+target.group);
    }
    async function undo() {
        for (let i=pending.length-1;i>=0;i--) {
            const p=pending[i];
            try {
                const current=await read(p.target);
                if (Math.abs(current-p.before)>.002) {
                    if (Math.abs(current-p.after)>.002) continue;
                    await write(p.target,p.before);
                }
                pending.splice(i,1);
            } catch (_) { /* Keep this entry for a manual retry. */ }
        }
        if (pending.length) throw Error("Неполная отмена. Проверь ZOI перед сохранением.");
    }
    async function apply(values,id) {
        if (pending.length) throw Error("Сначала отмени предыдущую подгонку.");
        if (!Number.isSafeInteger(id) || id<=0) throw Error("Игра не сообщила ID активного ZOI.");
        const list=await run("list",{entity_id:id});
        const changes=plan(values,list && (list.groups || list));
        for (const change of changes) {
            change.target={entity_id:id,group:change.group};
            change.before=await read(change.target);
        }
        try {
            for (const c of changes) {
                pending.push({target:c.target,before:c.before,after:c.value});
                await write(c.target,c.value);
            }
        } catch(e) { await undo(); throw e; }
        return changes.length;
    }
    return {apply,undo,hasUndo:()=>pending.length>0};
}
if (typeof module !== "undefined") module.exports=studioFit;
