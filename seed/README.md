# seed/ — dữ liệu mẫu 10 công ty

File `companyN_seed.sql.gz` (N = 1–10) và `company1_payrolls_only.sql.gz` đã nén gzip (giải nén ra đúng từng byte file `.sql` cũ) để repo nhẹ hơn.

Nạp vào MySQL (DB đã chạy Flyway):

```bash
gunzip -c seed/company1_seed.sql.gz | mysql -u<user> -p bosskin
```

Sinh lại (ghi ra stdout; cần nén lại nếu muốn commit):

```bash
python3 seed/generate_seed.py 1 | gzip -n -9 > seed/company1_seed.sql.gz
```

Không commit file `.sql` chưa nén (đã chặn ở `.gitignore`).
