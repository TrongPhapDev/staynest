export const searchProperties = (query: string | URLSearchParams, signal?: AbortSignal) => fetch(`/api/search?${query}`, { signal });
export const getPropertyCatalog = (id: number | string, page: number, signal?: AbortSignal) => fetch(`/api/properties/${id}?page=${page}`, { signal });
export const getRoomOptions = (id: number | string, query: string | URLSearchParams, signal?: AbortSignal) => fetch(`/api/room-options/${id}?${query}`, { signal });
