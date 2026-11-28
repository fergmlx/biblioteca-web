export type Role = "Usuario" | "Administrador"

export type Account = {
  id: string
  member: string
  name: string
  last: string
  maternal: string
  email: string
  phone: string
  role: Role
  active: boolean
  joined: string
}
