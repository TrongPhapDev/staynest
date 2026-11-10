"use client";

import { usePathname } from "next/navigation";
import { RoleAuthProvider } from "../../components/shared/auth-provider";
import { PortalShell } from "../../components/shared/portal-shell";

export default function Layout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();

  return (
    <RoleAuthProvider portal="admin">
      {pathname === "/admin/login" ? children : <PortalShell admin>{children}</PortalShell>}
    </RoleAuthProvider>
  );
}
