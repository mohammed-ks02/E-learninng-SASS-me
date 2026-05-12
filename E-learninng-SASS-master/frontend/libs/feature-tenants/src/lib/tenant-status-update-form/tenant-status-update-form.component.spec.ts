import { TestBed } from '@angular/core/testing';
import { TenantStatusUpdateFormComponent } from './tenant-status-update-form.component';

describe('TenantStatusUpdateFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TenantStatusUpdateFormComponent],
    }).compileComponents();
  });

  it('does not emit when the selected status matches the current lifecycle state', () => {
    const fixture = TestBed.createComponent(TenantStatusUpdateFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();

    fixture.componentRef.setInput('currentStatus', 'ACTIVE');
    fixture.detectChanges();
    component.submitted.subscribe(submittedSpy);
    component['submit']();

    expect(submittedSpy).not.toHaveBeenCalled();
  });

  it('emits the requested lifecycle transition', () => {
    const fixture = TestBed.createComponent(TenantStatusUpdateFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();

    fixture.componentRef.setInput('currentStatus', 'ACTIVE');
    fixture.detectChanges();
    component.submitted.subscribe(submittedSpy);
    component['form'].controls.status.setValue('SUSPENDED');
    component['submit']();

    expect(submittedSpy).toHaveBeenCalledWith({
      status: 'SUSPENDED',
    });
  });
});
