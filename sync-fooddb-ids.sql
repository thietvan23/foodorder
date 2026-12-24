-- Dừng các tiến trình ghi trước khi chạy. Chỉ nâng bộ đếm nếu ID kế tiếp đã được sử dụng hoặc thấp hơn MAX(id).
BEGIN;
SET LOCAL lock_timeout = '5s';
DO $sync$
DECLARE
    tbl text;
    generator regclass;
    max_id bigint;
    next_id bigint;
BEGIN
    FOREACH tbl IN ARRAY ARRAY['users','roles','categories','menus','carts','cart_items',
                               'orders','order_items','payments','reviews','notifications']
    LOOP
        EXECUTE format('LOCK TABLE public.%I IN SHARE ROW EXCLUSIVE MODE', tbl);
        generator := pg_get_serial_sequence('public.' || tbl, 'id')::regclass;
        IF generator IS NULL THEN
            RAISE EXCEPTION 'Thiếu bộ đếm IDENTITY cho %', tbl;
        END IF;
        EXECUTE format('SELECT max(id) FROM public.%I', tbl) INTO max_id;
        EXECUTE format('SELECT last_value + is_called::int FROM %s', generator) INTO next_id;
        IF next_id <= max_id THEN
            EXECUTE format('ALTER SEQUENCE %s RESTART WITH %s', generator, max_id + 1);
            RAISE NOTICE '%: % -> %', tbl, next_id, max_id + 1;
        END IF;
    END LOOP;
END $sync$;
COMMIT;
