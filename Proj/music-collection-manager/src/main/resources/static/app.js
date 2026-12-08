const navKeys = ["dashboard", "collection", "artists", "favorites", "history", "import"];
$("#nav").innerHTML = navKeys.map(key => `<a href="#${key}" data-nav="${key}">${icon(key)} ${names[key]}</a>`).join("");
$("#menu").innerHTML = icon("menu");
$("#data-menu").innerHTML = icon("data") + " Backup & export";
$("#menu").onclick = () => $("#menu").setAttribute("aria-expanded", $("#rail").classList.toggle("open"));
$(".skip").onclick = e => {
    e.preventDefault();
    $("#content").focus()
};
$("#data-menu").onclick = () => dialog("Backup & export", `<p>Save a complete collection backup, restore an existing one, or export a spreadsheet.</p>
 <a class="button" download href="/api/backup">Download JSON backup</a><a class="button" download href="/api/export.csv">Export CSV</a>
 <label>Restore JSON backup<input id="restore-file" type="file" accept=".json,application/json"></label>`);
changes["restore-file"] = async el => {
    const file = el.files[0];
    if (!file)
        return;
    let backup;
    try {
        backup = JSON.parse(await file.text())
    } catch {
        throw Error("Choose a valid JSON file.")
    }
    if (backup?.format !== "music-collection-manager" || backup.version !== 1 || !Array.isArray(backup.artists))
        throw Error("Unsupported backup file.");
    dialog("Replace your collection?", `<p><b>${esc(file.name)}</b> contains ${backup.artists.length} artists. Restoring replaces all current albums, reviews and history.</p><a class="text-link" download href="/api/backup">Download your current backup first</a>`, "Replace collection", async () => {
        await request("restore?confirmed=true", "POST", backup);
        await reload();
        go("#dashboard");
        notify("Collection restored.");
    });
};
function applyFilter(el) {
    const key = el.closest("[data-filters]").dataset.filters;
    filters[key][el.dataset.filter] = el.type === "checkbox" ? el.checked : el.value;
    if (key === "dashboard")
        return loadStats();
    $("#results").innerHTML = key === "artists" ? artistResults() : collectionResults(key);
}
document.addEventListener("input", event => {
    const el = event.target;
    if (el.dataset.filter === "q")
        applyFilter(el);
    if (el.closest("#draft-form"))
        editDraft(el);
    if (el.closest("#search-form") && el.name)
        importer[el.name] = el.value;
});
document.addEventListener("change", async event => {
    const el = event.target;
    try {
        if (el.dataset.rating) {
            saveRating(el);
            return
        }
        if (el.dataset.filter && el.dataset.filter !== "q") {
            await applyFilter(el);
            return
        }
        if (el.closest("#draft-form"))
            editDraft(el);
        if (changes[el.id])
            await changes[el.id](el);
    } catch (error) {
        report(error)
    }
});
document.addEventListener("click", async event => {
    const chart = event.target.closest("[data-chart]");
    if (chart) {
        inspectChart(chart);
        return
    }
    const el = event.target.closest("[data-action]");
    if (!el)
        return;
    try {
        const action = actions[el.dataset.action];
        if (!action)
            return;
        el.disabled = true;
        await ratingQueue;
        await action(el)
    }
    catch (error) {
        report(error)
    } finally {
        el.disabled = false
    }
});
document.addEventListener("keydown", event => {
    if (event.target.matches("circle[data-chart]") && ["Enter", " "].includes(event.key)) {
        event.preventDefault();
        inspectChart(event.target)
    }
    if (event.target.matches("input[data-rating]") && event.key === "Enter") {
        event.preventDefault();
        event.target.blur()
    }
});
document.addEventListener("submit", async event => {
    event.preventDefault();
    const form = event.target,
        handler = forms[form.id];
    if (!handler || form.dataset.saving)
        return;
    form.dataset.saving = "true";
    if (event.submitter)
        event.submitter.disabled = true;
    try {
        await ratingQueue;
        await handler(form)
    } catch (error) {
        report(error)
    } finally {
        delete form.dataset.saving;
        if (event.submitter)
            event.submitter.disabled = false
    }
});
async function render() {
    const token = ++state.version;
    const [route="dashboard", id] = location.hash.slice(1).split("/");
    state.page = route || "dashboard";
    state.id = id;
    const page = state.page,
        owner = {
            edition: "collection",
            song: "collection",
            artist: "artists"
        }[page] || page;
    $("#rail").classList.remove("open");
    $("#menu").setAttribute("aria-expanded", "false");
    $$("[data-nav]").forEach(a => {
        const selected = a.dataset.nav === owner;
        a.classList.toggle("active", selected);
        if (selected)
            a.setAttribute("aria-current", "page");
        else
            a.removeAttribute("aria-current")
    });
    $("#crumb").innerHTML = `Library &nbsp;/&nbsp; <b>${esc(names[page] || "Page")}</b>`;
    document.title = (id && current() ? labelOf(current()) : names[page] || "Library") + " · Side A";
    $("#content").setAttribute("aria-busy", "true");
    try {
        switch (page) {
        case "dashboard":
            await dashboardPage();
            break;
        case "collection":
        case "favorites":
            collectionPage(page);
            break;
        case "artists":
            artistsPage();
            break;
        case "history":
            historyPage();
            break;
        case "import":
            importPage();
            break;
        case "artist":
        case "song":
        case "edition":
            {
                const e = current();
                if (!e || e.kind !== page.toUpperCase()) {
                    pane(empty("This item is no longer available.", "collection", "Open collection"));
                    break
                }
                if (page === "artist")
                    await artistPage(e, token);
                else if (page === "song")
                    songPage(e);
                else
                    editionPage(e);
                break;
            }
        default:
            pane(empty("Page not found.", "dashboard", "Open dashboard"));
        }
    } catch (error) {
        if (token === state.version) {
            if (!$("#page-error"))
                pane("");
            report(error)
        }
    }
    finally {
        if (token === state.version)
            $("#content").setAttribute("aria-busy", "false")
    }
}
window.addEventListener("hashchange", async () => {
    await ratingQueue;
    await render();
    window.scrollTo(0, 0)
});
async function start() {
    try {
        await reload();
        await render()
    } catch (error) {
        pane(`<section class="panel"><h2>Could not open collection</h2><p class="sub">${esc(error.message)}</p>${button("Try again", "retry")}</section>`);
        $("#content").setAttribute("aria-busy", "false")
    }
}
actions.retry = start;
start();
