"use client";
import { useEffect, useState } from "react";
import {
  House,
  CalendarDays,
  Wallet,
  Sparkles,
  CircleCheck,
  Users,
} from "lucide-react";

const LOGO =
  "data:image/png;base64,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";
const TABS = {
  employee: [
    ["Home", House],
    ["Leave", CalendarDays],
    ["Pay", Wallet],
    ["AI", Sparkles],
  ],
  admin: [
    ["Dashboard", House],
    ["Approve", CircleCheck],
    ["Team", Users],
    ["AI", Sparkles],
  ],
};
const START = {
  employee: ["Home", "Leave", "AI"],
  admin: ["Dashboard", "Approve", "AI"],
};
const ASK = {
  employee: ["Leave balance", "My request status", "Next holiday"],
  admin: ["Pending requests", "Who is present?", "Payroll status"],
};

const CSS = `
.shr{font:500 13px/1.45 system-ui,sans-serif;color:#0F1B2D}
.shr{margin:0;padding:0!important;height:auto!important;min-height:0!important}.shr *{box-sizing:border-box}.shr .screen{overscroll-behavior:auto;scrollbar-width:thin}.shr button,.shr input,.shr select{font:inherit;color:inherit}.shr button{cursor:pointer;border:0;background:none}
.shr .stage{position:relative;display:flex;flex-direction:column;align-items:center;overflow:hidden;background:linear-gradient(#fff,#FFF1E9);padding:16px 12px;text-align:center}.shr h2{margin:8px 0 0;font-size:clamp(24px,3vw,36px);font-weight:800;line-height:1.2}.shr p{margin:4px 0;font-size:15px;color:#4B5563}.shr .phone{text-align:left}
.shr .logo{display:flex;align-items:center;gap:8px;font-size:24px;font-weight:800}.shr .logo img{width:38px}.shr .logo b{color:#EA580C}
.shr .roles{display:flex;margin:8px;border:2px solid #C2410C;border-radius:30px;padding:3px;background:#fff}.shr .roles button{padding:8px 20px;border-radius:24px;font-weight:700}.shr .roles .on{background:#C2410C;color:#fff}
.shr i{display:inline-block;min-width:18px;border-radius:9px;background:#DC2626;color:#fff;font-style:normal;font-size:11px;margin-left:5px}
.shr .area{position:relative;width:100%;height:clamp(440px,calc(100vh - 340px),620px)}
.shr .phone{position:absolute;top:8px;bottom:12px;left:50%;width:300px;margin-left:-150px;border:7px solid #111827;border-radius:44px;background:#F2F4F9;overflow:hidden;box-shadow:0 25px 50px #7C2D1233;transition:transform .7s,filter .5s}
.shr .p0{z-index:3}.shr .p1,.shr .p2{filter:blur(3px);opacity:.7;cursor:pointer}
.shr .p1{transform:translateX(min(310px,26vw)) perspective(900px) rotateY(-28deg) scale(.86)}
.shr .p2{transform:translateX(max(-310px,-26vw)) perspective(900px) rotateY(28deg) scale(.86)}
.shr .inner{display:flex;flex-direction:column;height:100%}.shr [inert]{pointer-events:none}
.shr .title{padding:16px 16px 8px;font-size:20px;font-weight:800}
.shr .screen{flex:1;min-height:0;overflow:auto;padding:0 12px}
.shr .card{display:block;width:100%;text-align:left;background:#fff;border:1px solid #E8EBF2;border-radius:16px;padding:13px;margin-bottom:9px}
.shr .brand{background:#C2410C;color:#fff}.shr .dark{background:#0F1B2D;color:#fff}.shr .green{background:#0F766E;color:#fff}.shr .me{margin-left:34px;width:auto}
.shr .big{display:block;font-size:25px;font-weight:800}
.shr label{display:block;font-weight:700;margin-bottom:7px}.shr input,.shr select{display:block;width:100%;border:1px solid #CBD2E0;border-radius:10px;padding:7px;background:#fff}
.shr .cta{width:100%;background:#C2410C;color:#fff;border-radius:20px;padding:10px;font-weight:700}.shr .cta.green{background:#0F766E}.shr .cta.dark{background:#0F1B2D}.shr .row{display:flex;gap:8px;margin-top:8px}
.shr .Pending{color:#B45309;font-weight:800}.shr .Approved{color:#0F766E;font-weight:800}.shr .Rejected{color:#B91C1C;font-weight:800}
.shr .chips{display:flex;gap:6px;overflow-x:auto;padding:5px 12px;flex:none}.shr .chips button{white-space:nowrap;background:#fff;border:1px solid #F3C3A8;border-radius:16px;padding:6px 10px;font-size:11px}
.shr .ask{display:flex;gap:6px;padding:3px 12px 8px}.shr .ask input{flex:1;min-width:0;border-radius:20px}.shr .ask button{background:#C2410C;color:#fff;border-radius:50%;width:36px}
.shr nav{display:flex;background:#fff;padding:6px 4px 10px;flex:none}.shr nav button{flex:1;display:flex;flex-direction:column;align-items:center;font-size:10px;border-radius:12px;padding:5px 0}.shr nav .on{background:#FFEADF;color:#9A3412}
.shr .alert{border-top:1px solid #EEF0F5;padding:7px 0}.shr .clear{color:#C2410C;font-weight:700;padding:4px 0}
.shr .two{display:flex;gap:9px}.shr .meter{height:8px;border-radius:8px;background:#E2E8F0}.shr .meter span{display:block;height:100%;border-radius:8px;background:#0F766E}
.shr .bars{display:flex;gap:10px;height:90px;align-items:flex-end;margin-top:8px}.shr .bars span{flex:1;display:flex;align-items:flex-end;justify-content:center;border-radius:7px;background:#0F766E;font-size:10px}
.shr .title{display:flex;align-items:center;gap:8px}.shr .title img{width:28px}.shr .mini{width:24px;vertical-align:middle;margin-right:8px}
.shr .toast{position:absolute;z-index:9;bottom:24px;background:#0F1B2D;color:#fff;border-radius:30px;padding:12px 20px;font-weight:700}
`;

const Card = ({ tone = "", onClick, children }) => (
  <button type="button" className={`card ${tone}`} onClick={onClick}>
    {children}
  </button>
);

export default function SamayaHRShowcase() {
  const [role, setRole] = useState("employee");
  const [front, setFront] = useState(0);
  const [tabs, setTabs] = useState(START);
  const [requests, setRequests] = useState([]);
  const [checkedIn, setCheckedIn] = useState(false);
  const [paid, setPaid] = useState(false);
  const [chat, setChat] = useState({ employee: [], admin: [] });
  const [form, setForm] = useState({ type: "Casual", date: "", reason: "" });
  const [text, setText] = useState("");
  const [note, setNote] = useState("");
  const [inbox, setInbox] = useState({ employee: [], admin: [] });
  const notify = (to, msg) =>
    setInbox((n) => ({ ...n, [to]: [msg, ...n[to]].slice(0, 5) }));
  const punch = () => {
    const word = checkedIn ? "out" : "in";
    setCheckedIn(!checkedIn);
    notify("admin", `Employee punched ${word}`);
    setNote(`Punched ${word}. Admin notified`);
  };
  const runPayroll = () => {
    if (paid) return setNote("Payroll is already completed");
    setPaid(true);
    notify("employee", "Your December payslip is ready");
    setNote("Payroll completed. Employee notified");
  };

  const pending = requests.filter((r) => r.status === "Pending");
  const left = (type) =>
    (type === "Casual" ? 6 : 4) -
    requests.filter((r) => r.type === type && r.status === "Approved").length;
  const present = checkedIn ? 113 : 112;

  useEffect(() => {
    if (!note) return;
    const t = setTimeout(() => setNote(""), 2600);
    return () => clearTimeout(t);
  }, [note]);

  const go = (tab) =>
    setTabs((t) => ({
      ...t,
      [role]: t[role].map((x, i) => (i === front ? tab : x)),
    }));
  const switchRole = (r) => {
    setRole(r);
    setText("");
  };

  const apply = (e) => {
    e.preventDefault();
    if (!form.date) return setNote("Please choose a date");
    if (requests.some((r) => r.date === form.date && r.status !== "Rejected"))
      return setNote("You already applied for this date");
    if (
      left(form.type) - pending.filter((r) => r.type === form.type).length <
      1
    )
      return setNote("No leave balance left");
    setRequests([{ ...form, id: Date.now(), status: "Pending" }, ...requests]);
    setForm({ ...form, date: "", reason: "" });
    notify(
      "admin",
      `New ${form.type.toLowerCase()} leave request for ${form.date}`,
    );
    setNote("Request sent to admin");
  };
  const decide = (id, status) => {
    setRequests(requests.map((r) => (r.id === id ? { ...r, status } : r)));
    notify("employee", `Your leave was ${status.toLowerCase()}`);
    setNote(`Leave ${status.toLowerCase()}. Employee notified`);
  };

  const answer = (q) => {
    const s = q.toLowerCase();
    if (/holiday/.test(s)) return "26 January, Republic Day.";
    if (/status|pending|request/.test(s))
      return role === "admin"
        ? `${pending.length} request(s) waiting.`
        : requests[0]
          ? `Your ${requests[0].date} request is ${requests[0].status.toLowerCase()}.`
          : "You have no leave requests.";
    if (/present|attendance/.test(s))
      return role === "admin"
        ? `${present} of 124 are present.`
        : checkedIn
          ? "You are checked in."
          : "You are not checked in.";
    if (/pay|salary/.test(s))
      return paid
        ? "December payroll is complete."
        : "December payroll is not processed yet.";
    if (/leave|balance/.test(s))
      return `Casual: ${left("Casual")} days. Sick: ${left("Sick")} days.`;
    return "I can help with leave, holidays, attendance and payroll.";
  };
  const ask = (q) => {
    if (!q.trim()) return;
    setChat((c) => ({ ...c, [role]: [...c[role], [q, answer(q)]] }));
    setText("");
  };

  const alerts = inbox[role].length > 0 && (
    <div className="card">
      <b>🔔 Notifications</b>
      {inbox[role].map((m, i) => (
        <div key={i} className="alert">
          {m}
        </div>
      ))}
      <button
        className="clear"
        onClick={() => setInbox((n) => ({ ...n, [role]: [] }))}
      >
        Clear all
      </button>
    </div>
  );

  const screen = (tab) => {
    if (tab === "AI")
      return (
        <>
          <div className="card dark">
            <img className="mini" src={LOGO} alt="" />
            <b>SamayaHR AI</b>
            <br />
            Ask me anything about HR
          </div>
          {chat[role].map(([q, a], i) => (
            <div key={i} className="msg">
              <div className="card brand me">{q}</div>
              <div className="card">{a}</div>
            </div>
          ))}
        </>
      );
    if (role === "employee") {
      if (tab === "Home")
        return (
          <>
            <Card tone="brand" onClick={punch}>
              <span className="big">
                {checkedIn ? "Punched in" : "Punched out"}
              </span>
              Tap to punch {checkedIn ? "out" : "in"}
            </Card>
            {alerts}
            <div className="card">
              My attendance this month<span className="big">96%</span>
              <div className="meter">
                <span style={{ width: "96%" }} />
              </div>
            </div>
            <Card onClick={() => go("Leave")}>
              Casual leave<span className="big">{left("Casual")} days</span>
              Apply for leave ›
            </Card>
            <Card onClick={() => go("Pay")}>
              <b>Payslip</b>
              <br />
              {paid ? "Ready to view" : "Processing"} ›
            </Card>
            <Card tone="dark" onClick={() => go("AI")}>
              <img className="mini" src={LOGO} alt="" />
              Ask SamayaHR AI
            </Card>
          </>
        );
      if (tab === "Leave")
        return (
          <>
            <div className="card">
              Casual <b>{left("Casual")}</b> · Sick <b>{left("Sick")}</b>
            </div>
            <form className="card" onSubmit={apply}>
              <label>
                Leave type
                <select
                  value={form.type}
                  onChange={(e) => setForm({ ...form, type: e.target.value })}
                >
                  <option>Casual</option>
                  <option>Sick</option>
                </select>
              </label>
              <label>
                Date
                <input
                  type="date"
                  value={form.date}
                  onChange={(e) => setForm({ ...form, date: e.target.value })}
                />
              </label>
              <label>
                Reason
                <input
                  value={form.reason}
                  placeholder="Optional"
                  onChange={(e) => setForm({ ...form, reason: e.target.value })}
                />
              </label>
              <button className="cta">Apply for leave</button>
            </form>
            {requests.map((r) => (
              <div key={r.id} className="card">
                <b>
                  {r.type} · {r.date}
                </b>
                <br />
                <span className={r.status}>{r.status}</span>
              </div>
            ))}
          </>
        );
      return (
        <>
          <div className="card dark">
            December 2026
            <span className="big">{paid ? "Payslip ready" : "Processing"}</span>
          </div>
          <Card
            onClick={() =>
              setNote(
                paid
                  ? "Sample payslip opened"
                  : "Admin has not run payroll yet",
              )
            }
          >
            View payslip ›
          </Card>
        </>
      );
    }
    if (tab === "Dashboard")
      return (
        <>
          {alerts}
          <Card tone="green" onClick={() => go("Team")}>
            Total headcount<span className="big">124</span>
            {present} present today ›
          </Card>
          <div className="card dark">
            Attendance this week
            <div className="bars">
              {[72, 80, 96, 85, 90].map((h, i) => (
                <span key={i} style={{ height: `${h}%` }}>
                  {["M", "T", "W", "T", "F"][i]}
                </span>
              ))}
            </div>
          </div>
          <div className="two">
            <Card onClick={() => setNote("Turnover this year: 8.2%")}>
              Turnover<span className="big">8.2%</span>
            </Card>
            <Card onClick={() => setNote("Retention this year: 91.8%")}>
              Retention<span className="big">91.8%</span>
            </Card>
          </div>
          <Card
            tone={pending.length ? "brand" : ""}
            onClick={() => go("Approve")}
          >
            Pending leave requests<span className="big">{pending.length}</span>
            Review ›
          </Card>
          <Card onClick={runPayroll}>
            <b>December payroll</b>
            <br />
            {paid ? "✓ Completed" : "Tap to run"}
          </Card>
        </>
      );
    if (tab === "Approve")
      return requests.length === 0 ? (
        <div className="card">
          No requests yet. Apply from the Employee view.
        </div>
      ) : (
        requests.map((r) => (
          <div key={r.id} className="card">
            <b>
              {r.type} leave · {r.date}
            </b>
            <br />
            {r.reason || "No reason given"}
            <br />
            {r.status === "Pending" ? (
              <div className="row">
                <button
                  className="cta green"
                  onClick={() => decide(r.id, "Approved")}
                >
                  Approve
                </button>
                <button
                  className="cta dark"
                  onClick={() => decide(r.id, "Rejected")}
                >
                  Reject
                </button>
              </div>
            ) : (
              <span className={r.status}>{r.status}</span>
            )}
          </div>
        ))
      );
    return [
      ["Design", 12],
      ["Engineering", 58],
      ["Sales", 34],
      ["HR", 20],
    ].map(([d, n]) => (
      <Card key={d} onClick={() => setNote(`${d}: ${n} people`)}>
        <b>{d}</b>
        <br />
        {n} people
      </Card>
    ));
  };

  return (
    <section className="shr">
      <style>{CSS}</style>
      <div className="stage">
        <div className="logo">
          <img src={LOGO} alt="" />
          <span>
            Samaya<b>HR</b>
          </span>
        </div>
        <h2>The SamayaHR mobile app</h2>
        <p>Punch in, apply for leave and get approvals, all from your phone.</p>
        <div className="roles">
          {["employee", "admin"].map((r) => (
            <button
              key={r}
              className={role === r ? "on" : ""}
              onClick={() => switchRole(r)}
            >
              {r === "admin" ? "Admin view" : "Employee view"}
              {r === "admin" && pending.length > 0 && <i>{pending.length}</i>}
            </button>
          ))}
        </div>
        <div className="area">
          {tabs[role].map((tab, i) => {
            const pos = (i - front + 3) % 3,
              active = pos === 0;
            return (
              <div
                key={role + i}
                className={`phone p${pos}`}
                onClick={active ? undefined : () => setFront(i)}
              >
                <div
                  className="inner"
                  ref={(el) => {
                    if (el) el.inert = !active;
                  }}
                >
                  <div className="title">
                    <img src={LOGO} alt="" />
                    {tab === "AI" ? "SamayaHR AI" : tab}
                  </div>
                  <div
                    className="screen"
                    ref={(el) => {
                      if (el && tab === "AI") el.scrollTop = el.scrollHeight;
                    }}
                  >
                    {screen(tab)}
                  </div>
                  {tab === "AI" && (
                    <>
                      <div className="chips">
                        {ASK[role].map((q) => (
                          <button key={q} onClick={() => ask(q)}>
                            {q}
                          </button>
                        ))}
                      </div>
                      <form
                        className="ask"
                        onSubmit={(e) => {
                          e.preventDefault();
                          ask(text);
                        }}
                      >
                        <input
                          value={text}
                          onChange={(e) => setText(e.target.value)}
                          placeholder="Ask anything…"
                        />
                        <button>➤</button>
                      </form>
                    </>
                  )}
                  <nav>
                    {TABS[role].map(([name, Icon]) => (
                      <button
                        key={name}
                        className={tab === name ? "on" : ""}
                        onClick={() => go(name)}
                      >
                        <Icon size={19} />
                        {name}
                        {(name === "Home" || name === "Dashboard") &&
                          inbox[role].length > 0 && <i>{inbox[role].length}</i>}
                        {name === "Approve" && pending.length > 0 && (
                          <i>{pending.length}</i>
                        )}
                      </button>
                    ))}
                  </nav>
                </div>
              </div>
            );
          })}
        </div>
        {note && (
          <div className="toast" role="status">
            {note}
          </div>
        )}
      </div>
    </section>
  );
}
