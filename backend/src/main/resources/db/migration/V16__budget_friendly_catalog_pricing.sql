-- V16: Budget-friendly Chennai pricing for seeded demo catalog items + zero minimum order amount
-- Safe, auditable updates scoped by seeded dish names and restaurants; no records deleted.

-- 1. Remove minimum order amount blocks on seeded Chennai demo restaurants
UPDATE restaurants
SET minimum_order_amount = 0.00
WHERE name IN (
  'Chennai Spice House',
  'Madras Tiffin Corner',
  'Chettinad Kitchen',
  'Arabian Grill House',
  'Green Leaf Veg Restaurant'
);

-- 2. Fix invalid zero/negative discount prices so effective price falls back to regular price
UPDATE food_items
SET discount_price = NULL
WHERE discount_price IS NOT NULL AND discount_price <= 0.00;

-- 3. Update seeded Chennai catalog dishes to realistic budget-friendly Chennai prices
-- Madras Tiffin Corner (Tiffins, Dosa, Coffee)
UPDATE food_items SET price = 45.00, discount_price = NULL WHERE name = 'Idli Sambar Plate';
UPDATE food_items SET price = 45.00, discount_price = NULL WHERE name = 'Medu Vada Pair';
UPDATE food_items SET price = 75.00, discount_price = 65.00 WHERE name = 'Ghee Podi Dosa';
UPDATE food_items SET price = 70.00, discount_price = NULL WHERE name = 'Masala Dosa';
UPDATE food_items SET price = 65.00, discount_price = 55.00 WHERE name = 'Ven Pongal Ghee';
UPDATE food_items SET price = 75.00, discount_price = NULL WHERE name = 'Onion Uttapam';
UPDATE food_items SET price = 65.00, discount_price = NULL WHERE name = 'Poori Masala';
UPDATE food_items SET price = 50.00, discount_price = NULL WHERE name = 'Rava Kesari';
UPDATE food_items SET price = 110.00, discount_price = 95.00 WHERE name = 'Mini Tiffin Combo';
UPDATE food_items SET price = 30.00, discount_price = NULL WHERE name = 'Madras Filter Coffee';

-- Chennai Spice House (Biryani, Parotta, Starters, Gravies, Seafood)
UPDATE food_items SET price = 160.00, discount_price = 145.00 WHERE name = 'Chicken Dum Biryani';
UPDATE food_items SET price = 220.00, discount_price = NULL WHERE name = 'Mutton Biryani';
UPDATE food_items SET price = 140.00, discount_price = 125.00 WHERE name = 'Chicken 65';
UPDATE food_items SET price = 160.00, discount_price = NULL WHERE name = 'Nethili Fish Fry';
UPDATE food_items SET price = 165.00, discount_price = NULL WHERE name = 'Madras Pepper Chicken';
UPDATE food_items SET price = 120.00, discount_price = NULL WHERE name = 'Kothu Parotta';
UPDATE food_items SET price = 180.00, discount_price = NULL WHERE name = 'Nattu Kozhi Kuzhambu';
UPDATE food_items SET price = 210.00, discount_price = NULL WHERE name = 'Prawn Thokku';
UPDATE food_items SET price = 220.00, discount_price = 195.00 WHERE name = 'Vanjaram Tawa Fry';
UPDATE food_items SET price = 75.00, discount_price = NULL WHERE name = 'Elaneer Payasam';

-- Chettinad Kitchen
UPDATE food_items SET price = 170.00, discount_price = 150.00 WHERE name = 'Chettinad Chicken Curry';
UPDATE food_items SET price = 210.00, discount_price = NULL WHERE name = 'Mutton Chukka Varuval';
UPDATE food_items SET price = 240.00, discount_price = NULL WHERE name = 'Crab Masala';
UPDATE food_items SET price = 230.00, discount_price = 205.00 WHERE name = 'Seeraga Samba Mutton Biryani';
UPDATE food_items SET price = 210.00, discount_price = NULL WHERE name = 'Karaikudi Pepper Prawn';
UPDATE food_items SET price = 125.00, discount_price = NULL WHERE name = 'Kal Dosa & Chicken Salna';
UPDATE food_items SET price = 110.00, discount_price = NULL WHERE name = 'Egg Kari Dosa';
UPDATE food_items SET price = 65.00, discount_price = NULL WHERE name = 'Ceylon Parotta';
UPDATE food_items SET price = 250.00, discount_price = NULL WHERE name = 'Nalli Nihari Chettinad';
UPDATE food_items SET price = 85.00, discount_price = NULL WHERE name = 'Kavuni Arisi Halwa';

-- Arabian Grill House
UPDATE food_items SET price = 180.00, discount_price = 165.00 WHERE name = 'Chicken Mandi';
UPDATE food_items SET price = 250.00, discount_price = NULL WHERE name = 'Mutton Mandi';
UPDATE food_items SET price = 175.00, discount_price = 155.00 WHERE name = 'Alfaham Charcoal Chicken';
UPDATE food_items SET price = 135.00, discount_price = NULL WHERE name = 'Classic Chicken Shawarma Plate';
UPDATE food_items SET price = 110.00, discount_price = NULL WHERE name = 'Peri Peri Shawarma Roll';
UPDATE food_items SET price = 170.00, discount_price = NULL WHERE name = 'Shish Tawook Skewers';
UPDATE food_items SET price = 95.00, discount_price = NULL WHERE name = 'Hummus with Khuboos';
UPDATE food_items SET price = 110.00, discount_price = 95.00 WHERE name = 'Crispy Falafel Platter';
UPDATE food_items SET price = 195.00, discount_price = NULL WHERE name = 'Mutton Seekh Kebab';
UPDATE food_items SET price = 120.00, discount_price = NULL WHERE name = 'Kunafa Cream Pastry';

-- Green Leaf Veg Restaurant
UPDATE food_items SET price = 125.00, discount_price = 110.00 WHERE name = 'South Indian Banana Leaf Meals';
UPDATE food_items SET price = 145.00, discount_price = NULL WHERE name = 'Paneer Butter Masala';
UPDATE food_items SET price = 130.00, discount_price = 115.00 WHERE name = 'Mushroom Biryani';
UPDATE food_items SET price = 140.00, discount_price = NULL WHERE name = 'Paneer Tikka Masala';
UPDATE food_items SET price = 110.00, discount_price = NULL WHERE name = 'Gobi Manchurian Dry';
UPDATE food_items SET price = 65.00, discount_price = NULL WHERE name = 'Butter Naan Basket';
UPDATE food_items SET price = 105.00, discount_price = NULL WHERE name = 'Veg Fried Rice';
UPDATE food_items SET price = 75.00, discount_price = NULL WHERE name = 'Curd Rice with Pomegranate';
UPDATE food_items SET price = 90.00, discount_price = NULL WHERE name = 'Bisibele Bath';
UPDATE food_items SET price = 55.00, discount_price = NULL WHERE name = 'Gulab Jamun Pair';
