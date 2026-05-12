import { TestBed } from '@angular/core/testing';
import { GenerateInvoiceFormComponent } from './generate-invoice-form.component';

describe('GenerateInvoiceFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [GenerateInvoiceFormComponent],
    }).compileComponents();
  });

  it('requires the finance identifiers before submit', () => {
    const fixture = TestBed.createComponent(GenerateInvoiceFormComponent);
    const component = fixture.componentInstance;

    component['submit']();

    expect(component['form'].invalid).toBe(true);
    expect(component['form'].controls.studentId.touched).toBe(true);
  });

  it('emits a typed invoice-generation payload with normalized optional idempotency key', () => {
    const fixture = TestBed.createComponent(GenerateInvoiceFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();
    component.submitted.subscribe(submittedSpy);

    component['form'].setValue({
      studentId: 'student-1',
      feePlanId: 'fee-plan-1',
      parentId: 'parent-1',
      idempotencyKey: '  ',
    });
    component['submit']();

    expect(submittedSpy).toHaveBeenCalledWith({
      studentId: 'student-1',
      feePlanId: 'fee-plan-1',
      parentId: 'parent-1',
      idempotencyKey: null,
    });
  });
});
