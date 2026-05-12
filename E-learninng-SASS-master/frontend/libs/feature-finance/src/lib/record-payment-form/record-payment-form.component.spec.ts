import { TestBed } from '@angular/core/testing';
import { RecordPaymentFormComponent } from './record-payment-form.component';

describe('RecordPaymentFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RecordPaymentFormComponent],
    }).compileComponents();
  });

  it('hydrates the payment form from the selected invoice', () => {
    const fixture = TestBed.createComponent(RecordPaymentFormComponent);
    const component = fixture.componentInstance;

    fixture.componentRef.setInput('invoice', {
      id: 'invoice-1',
      tenantId: 'tenant-1',
      studentId: 'student-1',
      parentId: 'parent-1',
      feePlanId: 'fee-plan-1',
      amount: 1200,
      currency: 'MAD',
      status: 'ISSUED',
      dueDate: '2026-04-01',
      issuedAt: '2026-03-29T08:00:00Z',
      totalPaid: 200,
      outstandingAmount: 1000,
      createdAt: '2026-03-29T08:00:00Z',
      updatedAt: '2026-03-29T08:00:00Z',
    });
    fixture.detectChanges();

    expect(component['form'].controls.amount.getRawValue()).toBe(1000);
    expect(component['form'].controls.currency.getRawValue()).toBe('MAD');
  });

  it('emits a typed payment payload when the form is valid', () => {
    const fixture = TestBed.createComponent(RecordPaymentFormComponent);
    const component = fixture.componentInstance;
    const submittedSpy = jest.fn();
    component.submitted.subscribe(submittedSpy);

    fixture.componentRef.setInput('invoice', {
      id: 'invoice-1',
      tenantId: 'tenant-1',
      studentId: 'student-1',
      parentId: 'parent-1',
      feePlanId: 'fee-plan-1',
      amount: 1200,
      currency: 'MAD',
      status: 'ISSUED',
      dueDate: '2026-04-01',
      issuedAt: '2026-03-29T08:00:00Z',
      totalPaid: 0,
      outstandingAmount: 1200,
      createdAt: '2026-03-29T08:00:00Z',
      updatedAt: '2026-03-29T08:00:00Z',
    });
    fixture.detectChanges();

    component['form'].controls.amount.setValue(500);
    component['form'].controls.method.setValue('CASH');
    component['form'].controls.reference.setValue('RCPT-001');
    component['form'].controls.paidAt.setValue('2026-03-29T10:15');
    component['submit']();

    expect(submittedSpy).toHaveBeenCalledWith(
      expect.objectContaining({
        amount: 500,
        currency: 'MAD',
        method: 'CASH',
        reference: 'RCPT-001',
      }),
    );
    expect(new Date(submittedSpy.mock.calls[0][0].paidAt).toISOString()).toBe(
      submittedSpy.mock.calls[0][0].paidAt,
    );
  });
});
