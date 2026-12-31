import { useMemo, useState } from "react";
import { Search, X } from "lucide-react";

export default function RolePageSearch({ pages = [], navigateTo }) {
  const [query, setQuery] = useState("");
  const [open, setOpen] = useState(false);
  const matches = useMemo(() => {
    const value = query.trim().toLowerCase();
    if (!value) return [];
    return pages.filter(page => page.title.toLowerCase().includes(value)).slice(0, 8);
  }, [pages, query]);

  const choose = page => {
    navigateTo?.(page.key);
    setQuery("");
    setOpen(false);
  };

  return <div className={`ui-role-page-search${open ? " is-open" : ""}`}>
    <button type="button" className="ui-role-page-search-toggle" aria-label={open ? "Close Page Search" : "Search Pages"} onClick={() => setOpen(value => !value)}>
      {open ? <X size={17} /> : <Search size={17} />}
    </button>
    <label className="ui-role-page-search-input-wrap">
      <Search size={16} aria-hidden="true" />
      <input aria-label="Search Pages" placeholder="Search Pages" value={query} onFocus={() => setOpen(true)} onChange={event => { setQuery(event.target.value); setOpen(true); }} onKeyDown={event => { if (event.key === "Escape") { setOpen(false); setQuery(""); } if (event.key === "Enter" && matches[0]) choose(matches[0]); }} />
    </label>
    {open && query.trim() && <div className="ui-role-page-search-results" role="listbox" aria-label="Matching Pages">
      {matches.length ? matches.map(page => <button type="button" role="option" aria-selected="false" key={page.key} onClick={() => choose(page)}>{page.title}</button>) : <p>No Matching Pages</p>}
    </div>}
  </div>;
}
