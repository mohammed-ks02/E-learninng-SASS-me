import { Component, inject, output } from '@angular/core';
import {
  PanelStateNoticeComponent,
  SurfacePanelComponent,
} from '@frontend/ui';
import { AttendanceFacade } from '../attendance.facade';
import { CreateAttendanceSessionPayload } from '../attendance.models';
import { AttendanceSessionFormComponent } from '../attendance-session-form/attendance-session-form.component';

@Component({
  selector: 'lib-attendance-create-session-page',
  imports: [
    AttendanceSessionFormComponent,
    PanelStateNoticeComponent,
    SurfacePanelComponent,
  ],
  templateUrl: './attendance-create-session-page.component.html',
  styleUrl: './attendance-create-session-page.component.css',
})
export class AttendanceCreateSessionPageComponent {
  private readonly facade = inject(AttendanceFacade);

  readonly sessionCreated = output<string>();
  readonly cancelRequested = output<void>();
  readonly vm = this.facade.vm;

  protected async createSession(
    payload: CreateAttendanceSessionPayload,
  ): Promise<void> {
    const session = await this.facade.createSession(payload);

    if (session) {
      this.sessionCreated.emit(session.id);
    }
  }

  protected cancel(): void {
    this.cancelRequested.emit();
  }
}
