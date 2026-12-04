-- Adiciona limite configurável de estoque baixo por medicamento (NULL = usa limite padrão do sistema)
ALTER TABLE medicamentos ADD COLUMN IF NOT EXISTS estoque_minimo INT;
