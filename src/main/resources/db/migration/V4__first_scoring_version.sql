-- The scoring rules approved for the first version of the website.
INSERT INTO scoring_versions
SET version_number = 1,
    status = 'PUBLISHED',
    published_at = CURRENT_TIMESTAMP,

    time_weight = 30,
    quality_weight = 30,
    completion_weight = 20,
    extension_weight = 10,
    penalty_weight = 10,

    delay_multiplier = 2,
    minor_deduction = 5,
    major_deduction = 15,
    critical_deduction = 40,
    fixed_refund = 0.5,
    extension_deduction = 25,
    penalty_multiplier = 10,
    abandoned_work_cap = 40,

    medium_work_from = 1000000,
    large_work_above = 5000000,
    small_work_factor = 1,
    medium_work_factor = 1.5,
    large_work_factor = 2,

    recent_under_years = 2,
    old_above_years = 4,
    recent_factor = 1,
    middle_factor = 0.7,
    old_factor = 0.4,

    minimum_works = 3,
    excellent_from = 85,
    good_from = 70,
    attention_from = 50,
    delay_flag_count = 2,
    delay_flag_months = 24,
    defect_flag_works = 2;
