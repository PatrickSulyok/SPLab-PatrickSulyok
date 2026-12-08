const $ = (selector, root=document) => root.querySelector(selector);
const $$ = (selector, root=document) => [...root.querySelectorAll(selector)];
const esc = value => String(value ?? "").replace(/[&<>"']/g, c => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;"
}[c]));
const names = {
    dashboard: "Dashboard",
    collection: "My Collection",
    artists: "Artists",
    favorites: "Favorites",
    history: "Rating History",
    import: "Import Album",
    artist: "Artist",
    edition: "Album",
    song: "Song"
};
const paths = {
    dashboard: "M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z",
    collection: "M4 4v16 M8 4v16 M12 4v16 M16 5l4 14",
    artists: "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M4 21c0-7 16-7 16 0",
    favorites: "M20.5 4.8c-2.6-2.2-6-.9-8.5 2-2.5-2.9-5.9-4.2-8.5-2C-2 10 5 15 12 21c7-6 14-11 8.5-16.2z",
    history: "M3 11a9 9 0 1 1 2 7 M3 4v7h7 M12 7v5l4 2",
    import: "M12 3v12 M7 10l5 5 5-5 M4 16v5h16v-5",
    data: "M4 6c0-5 16-5 16 0s-16 5-16 0 M4 6v12c0 5 16 5 16 0V6 M4 12c0 5 16 5 16 0",
    menu: "M3 6h18 M3 12h18 M3 18h18",
    song: "M9 17V6l10-2v11 M9 17a3 3 0 1 1-3-2h3 M19 15a3 3 0 1 1-3-2h3",
    clock: "M12 3a9 9 0 1 0 .1 0 M12 7v6l4 2",
    disc: "M12 3a9 9 0 1 0 .1 0 M12 9a3 3 0 1 0 .1 0",
    check: "M3 12l6 6L21 5",
    arrow: "M5 12h14 M13 6l6 6-6 6"
};
function icon(key) {
    return `<svg class="icon" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="${paths[key]}"/></svg>`
}
const state = {
    roots: [],
    byId: new Map(),
    parent: new Map(),
    all: [],
    page: "dashboard",
    id: null,
    version: 0
};
const actions = {},
    changes = {},
    forms = {};
let messageTimer;
function notify(text) {
    clearTimeout(messageTimer);
    $("#toast").textContent = text;
    messageTimer = setTimeout(() => $("#toast").textContent = "", 4200)
}
function report(error) {
    const message = error.message || "Something went wrong.";
    const box = $("#modal").open ? $("#modal .notice") : $("#page-error");
    if (box) {
        box.textContent = message;
        box.scrollIntoView({
            block: "nearest"
        })
    } else
        notify(message);
}
async function request(path, method="GET", body) {
    let response;
    try {
        response = await fetch("/api/" + path, {
            method,
            headers: body === undefined ? {} : {
                "Content-Type": "application/json"
            },
            body: body === undefined ? undefined : JSON.stringify(body)
        })
    }
    catch {
        throw Error("Could not reach the local application. Check that Spring Boot is running.")
    }
    if (!response.ok) {
        let detail;
        try {
            detail = await response.json()
        } catch {}
        throw Error(detail?.message || `Request failed (${response.status}).`)
    }
    if (response.status === 204)
        return;
    return response.json();
}
async function reload() {
    const roots = await request("collection"),
        byId = new Map(),
        parent = new Map(),
        all = [];
    function index(node, owner) {
        byId.set(node.id, node);
        parent.set(node.id, owner);
        all.push(node);
        node.children.forEach(c => index(c, node))
    }
    roots.forEach(n => index(n, null));
    Object.assign(state, {
        roots,
        byId,
        parent,
        all
    });
}
function ancestor(e, kind) {
    while (e && e.kind !== kind)
        e = state.parent.get(e.id);
    return e
}
function current() {
    return state.byId.get(state.id)
}
function tracks(e) {
    return e.children.flatMap(d => d.children)
}
function progress(e) {
    const songs = tracks(e);
    const rated = songs.filter(s => s.personal != null && s.general != null).length;
    return {
        rated,
        total: songs.length,
        percent: songs.length ? Math.round(rated / songs.length * 100) : 0
    }
}
function progressBar(rated, total) {
    return `<div class="progress"><i style="width:${total ? Math.round(rated / total * 100) : 0}%"></i></div><small>${rated} of ${total} songs fully rated</small>`
}
function dateNow() {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`
}
const fmtDate = value => value ? new Date(value.length === 10 ? value + "T12:00:00" : value).toLocaleDateString(undefined, {
    year: "numeric",
    month: "short",
    day: "numeric"
}) : "—";
const score = value => value == null ? "—" : Number(value).toFixed(1);
function duration(value, long=false) {
    if (value == null)
        return "—";
    const h = Math.floor(value / 3600),
        m = Math.floor(value % 3600 / 60),
        s = value % 60;
    if (long)
        return h ? `${h}h ${m}m` : m ? `${m}m ${s}s` : `${s}s`;
    return `${Math.floor(value / 60)}:${String(s).padStart(2, "0")}`;
}
const titleCase = s => String(s ?? "").toLowerCase().replaceAll("_", " ").replace(/(^| )\w/g, x => x.toUpperCase()).replace(/^Ep$/, "EP");
const hue = s => [...String(s)].reduce((v, c) => (v * 31 + c.charCodeAt(0)) % 360, 257);
function cover(e, mini=false, sample=false) {
    const url = /^https:\/\//i.test(e?.coverUrl || "") ? e.coverUrl : null;
    return `<div aria-hidden="true" class="cover ${mini ? "mini" : ""}" style="--h:${hue(e?.title + e?.id)}">${url ? `<img alt="" ${sample ? 'crossorigin="anonymous" data-sample' : ""} loading="lazy" referrerpolicy="no-referrer" src="${esc(url)}">` : ""}</div>`;
}
function empty(text, link="", label="") {
    return `<p class="empty">${esc(text)} ${link ? `<a href="#${link}">${esc(label)} →</a>` : ""}</p>`
}
function heading(title, sub="", extra="") {
    return `<div class="heading"><div><h1>${esc(title)}</h1>${sub ? `<p class="sub">${esc(sub)}</p>` : ""}</div>${extra}</div>`
}
function button(label, action, id="", style="") {
    return `<button type="button" class="${style}" data-action="${action}" data-id="${esc(id)}">${esc(label)}</button>`
}
function heart(e) {
    return `<button type="button" class="heart ${e.favorite ? "on" : ""}" aria-pressed="${e.favorite}" aria-label="${e.favorite ? "Remove from" : "Add to"} favorites" data-action="favorite" data-id="${e.id}">${icon("favorites")}</button>`
}
function options(items, selected) {
    return items.map(([v, t]) => `<option value="${esc(v)}" ${String(v) === String(selected) ? "selected" : ""}>${esc(t)}</option>`).join("")
}
function field(name, label, value="", extra="", type="text") {
    return `<label>${esc(label)}<input name="${name}" type="${type}" value="${esc(value)}" ${extra}></label>`
}
function metric(label, value, detail, ic) {
    return `<div class="metric"><span>${icon(ic)} ${esc(label)}</span><strong>${esc(value)}</strong><small>${esc(detail)}</small></div>`
}
function dialog(title, html, submit, handler) {
    $("#dialog-content").innerHTML = `<form id="dialog-form"><h2>${esc(title)}</h2><div class="stack">${html}</div><p class="notice" role="alert"></p><div class="actions"><button type="button" data-action="close">Close</button>${submit ? `<button class="primary" type="submit">${esc(submit)}</button>` : ""}</div></form>`;
    forms["dialog-form"] = async form => {
        await handler(new FormData(form));
        if ($("#modal").open)
            $("#modal").close()
    };
    if (!$("#modal").open)
        $("#modal").showModal();
}
actions.close = () => $("#modal").close();
function linkTo(e) {
    if (!e)
        return "#collection";
    if (e.kind === "ARTIST")
        return "#artist/" + e.id;
    if (e.kind === "SONG")
        return "#song/" + e.id;
    if (e.kind === "EDITION")
        return "#edition/" + e.id;
    if (e.kind === "ALBUM")
        return e.children.length ? linkTo(e.children[0]) : linkTo(ancestor(e, "ARTIST"));
    return linkTo(ancestor(e, "EDITION"));
}
function pane(html) {
    $("#content").innerHTML = `<p id="page-error" class="notice" role="alert"></p>${html}`
}
async function sync() {
    await reload();
    await render()
}
function go(hash) {
    if (location.hash === hash)
        return render();
    location.hash = hash
}
document.addEventListener("load", event => {
    const img = event.target;
    if (!(img instanceof HTMLImageElement) || !img.hasAttribute("data-sample")) return;
    const header = img.closest(".album-head");
    if (!header) return;
    const canvas = document.createElement("canvas");
    canvas.width = canvas.height = 1;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    try {
        ctx.drawImage(img, 0, 0, 1, 1);
        const [r,g,b] = ctx.getImageData(0, 0, 1, 1).data;
        header.style.setProperty("--cover-color", "rgb(" + [r,g,b].join(" ") + ")");
    } catch {}
}, true);

document.addEventListener("error", event => {
    const img = event.target;
    if (!(img instanceof HTMLImageElement) || !img.closest(".cover")) return;
    if (img.hasAttribute("data-sample")) {
        img.removeAttribute("data-sample");
        img.removeAttribute("crossorigin");
        img.src = img.src;
    } else {
        img.hidden = true;
    }
}, true);
