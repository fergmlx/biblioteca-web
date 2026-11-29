import { Injectable, computed, inject } from "@angular/core"
import type { Account, SessionRole } from "../models"
import { DatabaseStore } from "./database.store"
import { UiService } from "./ui.service"

@Injectable({ providedIn: "root" })
export class AuthService {
  private store = inject(DatabaseStore)
  private ui = inject(UiService)
  readonly user = computed(() => this.store.db().accounts.find(a => a.id === this.store.db().userId) ?? null)
  readonly role = computed<SessionRole>(() => !this.user() ? "guest" : this.user()!.role === "Administrador" ? "admin" : "user")

  userName(id: string) {
    const a = this.store.db().accounts.find(x => x.id === id)
    return a ? `${a.name} ${a.last} ${a.maternal}` : "Lector"
  }
  gate(next: string) {
    if (this.user()) return true
    this.ui.notify("Inicia sesión para continuar", "error")
    this.ui.navigate(`/login?next=${encodeURIComponent(next)}`)
    return false
  }
  async login(email: string, password: string) {
    const result = await this.store.send("POST", "sesion", { email, password })
    return { ...result, role: this.role() }
  }
  register(values: Record<string, string>) {
    return this.store.send("POST", "registro", values)
  }
  logout() { return this.store.send("DELETE", "sesion") }
  updateProfile(patch: Partial<Account>) { return this.store.send("PUT", "perfil", patch) }
  resetPassword(token: string, password: string) { return this.store.send("POST", "restablecer", { token, password }) }
  recoveryLink(id: string) { return this.store.send<{ token: string }>("POST", "admin/recuperacion", { id }) }
  saveAccount(account: Partial<Account> & { password: string }) {
    return this.store.send(account.id ? "PUT" : "POST", "admin/usuarios", account)
  }
  toggleAccount(id: string) {
    const account = this.store.db().accounts.find(a => a.id === id)
    return this.store.send("PUT", "admin/usuarios/estado", { id, active: !account?.active })
  }
}
