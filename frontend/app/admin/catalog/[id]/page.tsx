import { notFound } from "next/navigation";
import { PropertyRooms } from "../../../../components/shared/partner-catalog";
export default async function Page({params}:{params:Promise<{id:string}>}){const {id}=await params;if(!/^[1-9]\d*$/.test(id))notFound();return <PropertyRooms id={id}/>;}
