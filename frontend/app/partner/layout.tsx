"use client";

import { usePathname } from "next/navigation";
import { RoleAuthProvider } from "../../components/shared/auth-provider";
import { PartnerShell } from "../../components/partner/partner-shell";

export default function Layout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();

  return (
    <RoleAuthProvider portal="partner">
      {pathname === "/partner" || pathname === "/partner/login" ? children : <PartnerShell>{children}</PartnerShell>}
    </RoleAuthProvider>
  );
}
