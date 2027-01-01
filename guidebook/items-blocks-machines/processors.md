---
navigation:
  parent: items-blocks-machines/items-blocks-machines-index.md
  title: Processors
  icon: logic_processor
  position: 010
categories:
- misc ingredients blocks
item_ids:
- ae2:logic_processor
- ae2:calculation_processor
- ae2:engineering_processor
- ae2:printed_silicon
- ae2:printed_logic_processor
- ae2:printed_calculation_processor
- ae2:printed_engineering_processor
- gtceu:silicon_ingot
---

# Processors

<Row>
  <ItemImage id="logic_processor" scale="4" />

  <ItemImage id="calculation_processor" scale="4" />

  <ItemImage id="engineering_processor" scale="4" />
</Row>

Processors are one of the primary ingredients in AE2 [devices](../ae2-mechanics/devices.md) and machines.
In GTOCEuM, the laser engraver prints both parts and the circuit assembler combines them.

## Production Steps

<Column gap="5">
  1.  Make a <ItemLink id="gtceu:silicon_plate" /> from a <ItemLink id="gtceu:silicon_ingot" />.
      Use a gold plate for logic, a Certus Quartz plate for calculation or a diamond plate for engineering.

  <br />

  2.  Engrave each plate with its matching [press](presses.md). You can reuse the presses.

  <Row>
    <RecipeFor id="printed_silicon" />

    <RecipeFor id="printed_logic_processor" />
  </Row>

  <Row>
    <RecipeFor id="printed_calculation_processor" />

    <RecipeFor id="printed_engineering_processor" />
  </Row>

  <br />

  3.  Combine printed silicon and the printed circuit with redstone dust, a ULV circuit and
      144 mB of molten soldering alloy in the circuit assembler.

  <Row>
    <RecipeFor id="logic_processor" />

    <RecipeFor id="calculation_processor" />
  </Row>

  <RecipeFor id="engineering_processor" />
</Column>
