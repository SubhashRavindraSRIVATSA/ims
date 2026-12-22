import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { ProductCreation } from './product-creation';

describe('ProductCreation', () => {
  let fixture: ComponentFixture<ProductCreation>;
  let component: ProductCreation;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductCreation],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(ProductCreation);
    component = fixture.componentInstance;
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:8080/api/categories').flush([]);
  });

  it('is in create mode without an id and requires name and category', () => {
    expect(component.isEdit).toBe(false);
    expect(component.form.valid).toBe(false);
    component.form.patchValue({ name: 'Rice', categoryId: 1, supermarketId: 1 });
    expect(component.form.valid).toBe(true);
  });
});
