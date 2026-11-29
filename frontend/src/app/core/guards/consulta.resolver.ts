import { inject } from "@angular/core"
import { ResolveFn } from "@angular/router"
import { DatabaseStore } from "../services/database.store"

export const consultarVista: ResolveFn<void> = async (route, state) => {
  const store = inject(DatabaseStore)
  const parts = state.url.split(/[?#]/)[0].split("/").filter(Boolean)
  const admin = parts[0] === "admin"
  const params: Record<string, string> = {}
  const id = route.paramMap.get("id")
  if (id) {
    params["resource"] = parts[admin ? 1 : 0]
    params["id"] = id
  }
  if (admin) params["scope"] = "admin"
  else if (["prestamos", "solicitudes", "favoritos", "perfil", "mis-circulos"].includes(parts[0])) params["scope"] = "cuenta"
  await store.load(true, params)
}
