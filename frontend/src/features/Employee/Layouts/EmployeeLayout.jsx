import Sidebar from "../Components/Sidebar.jsx";
import Navbar from "../Components/Navbar.jsx";
import RoleAppLayout from "@/layout/RoleAppLayout";

export default function EmployeeLayout({ children, currentPage, navigateTo, onLogout, pageTitle, pageOptions }) {
  return <RoleAppLayout
    sidebar={<Sidebar currentPage={currentPage} navigateTo={navigateTo} onLogout={onLogout} />}
    topbar={<Navbar onLogout={onLogout} pageTitle={pageTitle} currentPage={currentPage} navigateTo={navigateTo} pageOptions={pageOptions} />}
  >{children}</RoleAppLayout>;
}
