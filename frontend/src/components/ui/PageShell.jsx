import { PageHeader } from "./DesignSystem";

export default function PageShell({ title, subtitle, actions, children, className = "" }) {
  return <div className={`ui-page-container ${className}`.trim()}>
    <PageHeader title={title} description={subtitle} actions={actions} />
    <div className="ui-page-content">{children}</div>
  </div>;
}
