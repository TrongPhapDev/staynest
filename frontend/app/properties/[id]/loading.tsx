import { Header } from "../../../components/shared/header";
import { PropertyDetailSkeleton } from "../../../components/guest/property-detail";

export default function Loading() {
  return (
    <>
      <Header />
      <PropertyDetailSkeleton />
    </>
  );
}

