import Sidebar from "../components/Sidebar.jsx";
import TopNav from "../components/Navbar.jsx";
import RoleAppLayout from "@/layout/RoleAppLayout";

export default function SuperAdminLayout({ children, currentPage, navigateTo, onLogout, pageTitle, pageOptions }) {
  return <RoleAppLayout
    sidebar={<Sidebar currentPage={currentPage} navigateTo={navigateTo} onLogout={onLogout} />}
    topbar={<TopNav onLogout={onLogout} pageTitle={pageTitle} currentPage={currentPage} navigateTo={navigateTo} pageOptions={pageOptions} />}
  >{children}</RoleAppLayout>;
}
