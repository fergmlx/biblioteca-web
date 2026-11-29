import { ButtonComponent } from "@shared/components/button/button.component"
import { Component, inject } from "@angular/core"
import { UiService } from "@core/services"
import { AuthShellComponent } from "@layouts/auth-shell/auth-shell.component"

@Component({
  selector: "app-forgot-password",
  imports: [ButtonComponent, AuthShellComponent],
  templateUrl: "./forgot-password.component.html",
})
export class ForgotPasswordComponent {
  ui = inject(UiService)
}
