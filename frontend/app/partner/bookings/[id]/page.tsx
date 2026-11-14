import { notFound } from "next/navigation";
import { BookingDetail } from "../../../../components/shared/booking-detail";
export default async function Page({params}:{params:Promise<{id:string}>}){const {id}=await params;if(!/^[1-9]\d*$/.test(id)||!Number.isSafeInteger(Number(id)))notFound();return <div className="partner-page"><BookingDetail id={id}/></div>;}
