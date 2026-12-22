-- ============================================================================
-- Tenant / POS V10: Parametrización por defecto de marcas populares de consumo
-- masivo en supermercados y minimercados de Colombia.
-- Inserción idempotente (INSERT IGNORE) respetando uk_marca_descripcion.
-- ============================================================================

INSERT IGNORE INTO `marca` (`descripcion`, `abreviatura`, `activo`) VALUES
  -- Genérica / sin marca (granel, fruver, marca propia)
  ('Genérica', 'GEN', 1),

  -- Lácteos, margarinas y derivados
  ('Alpina', 'ALP', 1),
  ('Alquería', 'ALQ', 1),
  ('Colanta', 'COL', 1),
  ('Parmalat', 'PAR', 1),
  ('Algarra', 'ALG', 1),
  ('La Fina', 'LFI', 1),
  ('Rama', 'RAM', 1),

  -- Despensa básica (arroz, harinas, pastas, sal, azúcar, aceites y salsas)
  ('Diana', 'DIA', 1),
  ('Roa', 'ROA', 1),
  ('Florhuila', 'FLH', 1),
  ('P.A.N.', 'PAN', 1),
  ('Haz de Oros', 'HZO', 1),
  ('Doria', 'DOR', 1),
  ('La Muñeca', 'LMU', 1),
  ('Refisal', 'REF', 1),
  ('Manuelita', 'MAN', 1),
  ('Incauca', 'INC', 1),
  ('Riopaila', 'RIO', 1),
  ('Premier', 'PRM', 1),
  ('Gourmet', 'GOU', 1),
  ('Oliosoya', 'OLI', 1),
  ('Fruco', 'FRU', 1),
  ('Maggi', 'MAG', 1),

  -- Café, chocolate, panadería y desayunos
  ('Sello Rojo', 'SRJ', 1),
  ('Águila Roja', 'AGR', 1),
  ('Juan Valdez', 'JVD', 1),
  ('Colcafé', 'CCF', 1),
  ('Nescafé', 'NSC', 1),
  ('Luker', 'LUK', 1),
  ('Corona', 'COR', 1),
  ('Bimbo', 'BIM', 1),
  ('Ramo', 'RMO', 1),
  ('Quaker', 'QUA', 1),

  -- Bebidas, aguas, jugos y cervezas
  ('Coca-Cola', 'COC', 1),
  ('Postobón', 'PST', 1),
  ('Pepsi', 'PEP', 1),
  ('Brisa', 'BRI', 1),
  ('Cristal', 'CRI', 1),
  ('Hit', 'HIT', 1),
  ('Pony Malta', 'PNY', 1),
  ('Águila', 'AGU', 1),
  ('Poker', 'POK', 1),
  ('Club Colombia', 'CLC', 1),
  ('Costeña', 'COS', 1),
  ('Gatorade', 'GAT', 1),

  -- Galletas, snacks, confitería y cereales
  ('Noel', 'NOE', 1),
  ('Colombina', 'CLB', 1),
  ('Margarita', 'MRG', 1),
  ('Yupi', 'YUP', 1),
  ('Super Ricas', 'SRC', 1),
  ('Nacional de Chocolates', 'NCH', 1),
  ('Nestlé', 'NST', 1),
  ('Kellogg''s', 'KEL', 1),

  -- Carnes frías, enlatados y huevos
  ('Zenú', 'ZEN', 1),
  ('Rica', 'RIC', 1),
  ('Pietrán', 'PIE', 1),
  ('Van Camp''s', 'VCP', 1),
  ('Isabel', 'ISA', 1),
  ('Kikes', 'KIK', 1),

  -- Aseo del hogar y papel
  ('Familia', 'FAM', 1),
  ('Scott', 'SCO', 1),
  ('Rosal', 'ROS', 1),
  ('Fab', 'FAB', 1),
  ('Ariel', 'ARI', 1),
  ('Dersa', 'DER', 1),
  ('Blancox', 'BLX', 1),
  ('Fabuloso', 'FBL', 1),
  ('Axion', 'AXI', 1),
  ('Suavitel', 'SUV', 1),

  -- Cuidado personal y bebés
  ('Colgate', 'CLG', 1),
  ('Protex', 'PRX', 1),
  ('Palmolive', 'PLM', 1),
  ('Dove', 'DOV', 1),
  ('Rexona', 'REX', 1),
  ('Head & Shoulders', 'HDS', 1),
  ('Pantene', 'PNT', 1),
  ('Nosotras', 'NOS', 1),
  ('Winny', 'WIN', 1),
  ('Pequeñín', 'PEQ', 1),

  -- Mascotas
  ('Dog Chow', 'DCH', 1),
  ('Cat Chow', 'CCH', 1);
